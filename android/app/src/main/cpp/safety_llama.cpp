// JNI bridge between Kotlin (NativeLlama in SafetyClassifier.kt) and llama.cpp.
//
// Why not llama.cpp's own Android sample? It is a chat app: it remembers earlier messages, samples
// randomly, does not enforce a grammar and writes prompts to the system log. A safety filter needs the
// opposite. This bridge
//   * reads the system prompt once and keeps it, so each message only costs its own tokens
//   * forgets every message as soon as it is classified
//   * is deterministic (always the most likely token) and can only produce JSON the grammar allows
//   * never logs message text
//
// Written for llama.cpp release b13604. The C API changes between releases, so build that tag.

#include <jni.h>
#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdio>
#include <functional>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#ifdef __ANDROID__
#include <android/log.h>
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "SafetyLlama", __VA_ARGS__)
#else
#define LOGE(...) do { std::fprintf(stderr, __VA_ARGS__); std::fprintf(stderr, "\n"); } while (0)
#endif

namespace {

struct Engine {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
    llama_sampler * grammar = nullptr;
    llama_batch_ext * batch = nullptr;
    int n_batch = 0;
    int n_ctx = 0;
    int n_prefix = 0;                  // tokens of the system prompt that stay in memory
    std::vector<llama_token> before;   // user header
    std::vector<llama_token> after;    // end of user turn + assistant header
    std::atomic<bool> cancel{false};
    std::mutex mutex;

    ~Engine() {
        if (batch) llama_batch_ext_free(batch);
        if (grammar) llama_sampler_free(grammar);
        if (ctx) llama_free(ctx);
        if (model) llama_model_free(model);
    }
};

std::vector<llama_token> tokenize(const llama_vocab * vocab, const std::string & text, bool add_bos, bool parse_special) {
    int n = -llama_tokenize(vocab, text.data(), (int32_t) text.size(), nullptr, 0, add_bos, parse_special);
    std::vector<llama_token> out(n > 0 ? n : 0);
    if (n > 0) llama_tokenize(vocab, text.data(), (int32_t) text.size(), out.data(), n, add_bos, parse_special);
    return out;
}

// Feed tokens to the model in chunks. Only the last token needs an output.
bool decode(Engine & e, const std::vector<llama_token> & tokens, int pos) {
    for (size_t i = 0; i < tokens.size(); i += e.n_batch) {
        const size_t end = std::min(tokens.size(), i + e.n_batch);
        llama_batch_ext_clear(e.batch);
        for (size_t j = i; j < end; ++j) {
            const int32_t idx = llama_batch_ext_add_token(e.batch, 0, tokens[j]);
            const llama_pos p = pos + (int) j;
            if (idx < 0 || !llama_batch_ext_set_pos(e.batch, idx, &p)) return false;
            if (j + 1 == tokens.size()) llama_batch_ext_set_output_logits(e.batch, idx, true);
        }
        if (llama_process(e.ctx, LLAMA_PROCESS_TYPE_DECODE, e.batch) != 0) return false;
    }
    return true;
}

// The most likely token that the grammar allows. Checking the top token first is cheap, and after
// fine-tuning it is nearly always allowed, so the slow full check rarely runs.
llama_token pick(Engine & e) {
    const float * logits = llama_get_logits_ith(e.ctx, -1);
    const int n_vocab = llama_vocab_n_tokens(e.vocab);
    llama_token best = 0;
    for (llama_token t = 1; t < n_vocab; ++t) if (logits[t] > logits[best]) best = t;

    llama_token_data one = {best, logits[best], 0.0f};
    llama_token_data_array single = {&one, 1, -1, false};
    llama_sampler_apply(e.grammar, &single);
    if (std::isfinite(one.logit)) return best;

    std::vector<llama_token_data> all(n_vocab);
    for (llama_token t = 0; t < n_vocab; ++t) all[t] = {t, logits[t], 0.0f};
    llama_token_data_array cur = {all.data(), all.size(), -1, false};
    llama_sampler_apply(e.grammar, &cur);
    best = -1;
    float top = -INFINITY;
    for (size_t i = 0; i < cur.size; ++i) if (cur.data[i].logit > top) { top = cur.data[i].logit; best = cur.data[i].id; }
    return best;
}

// Reads the system prompt, or fetches what an earlier start made of it. Android makes us let go of the model all the time, and on
// a slow phone reading those few hundred words again takes longer than the message itself. The file holds the system prompt and
// nothing else: no message has been seen yet when it is written. One that does not fit exactly is made again.
bool read_prefix(Engine & e, const std::vector<llama_token> & prefix, const std::string & kept) {
    llama_memory_t memory = llama_get_memory(e.ctx);
    std::vector<llama_token> found(prefix.size());
    size_t n = 0;
    if (FILE * f = std::fopen(kept.c_str(), "rb")) {
        std::fclose(f);
        if (llama_state_seq_load_file(e.ctx, kept.c_str(), 0, found.data(), found.size(), &n) > 0 && n == prefix.size() && found == prefix &&
            llama_memory_seq_pos_max(memory, 0) == (llama_pos) prefix.size() - 1) return true;
        llama_memory_seq_rm(memory, 0, -1, -1);
        std::remove(kept.c_str());
    }
    if (!decode(e, prefix, 0)) return false;
    const std::string half = kept + ".new";   // so that a phone that dies half way leaves nothing broken
    if (llama_state_seq_save_file(e.ctx, half.c_str(), 0, prefix.data(), prefix.size()) == 0 || std::rename(half.c_str(), kept.c_str()) != 0) std::remove(half.c_str());
    return true;
}

std::string bytes_to_string(JNIEnv * env, jbyteArray a) {
    std::string s(env->GetArrayLength(a), '\0');
    env->GetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<jbyte *>(&s[0]));
    return s;
}

}  // namespace

// Text crosses the bridge as UTF-8 bytes. JNI strings use a different encoding that breaks emoji.

extern "C" JNIEXPORT jlong JNICALL
Java_app_safetykeyboard_detect_NativeLlama_load(
        JNIEnv * env, jobject, jbyteArray j_path, jbyteArray j_system, jbyteArray j_grammar, jint n_ctx, jint n_threads, jboolean lean) {
    llama_log_set([](ggml_log_level level, const char * text, void *) {
        if (level == GGML_LOG_LEVEL_ERROR) LOGE("%s", text);
    }, nullptr);
    llama_backend_init();

    auto * e = new Engine();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;  // CPU only: predictable on every phone
    // llama.cpp likes to make a second copy of the weights, laid out for this processor. It is faster, but it is memory
    // that Android cannot take back. Without it the weights stay in the mapped file, which can be dropped at any time.
    mp.use_extra_bufts = !lean;
    const std::string path = bytes_to_string(env, j_path);
    e->model = llama_model_load_from_file(path.c_str(), mp);
    if (!e->model) { LOGE("could not load the model file"); delete e; return 0; }
    e->vocab = llama_model_get_vocab(e->model);

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = n_ctx;
    cp.n_batch = 256;
    cp.n_ubatch = 256;
    cp.n_threads = n_threads;
    cp.n_threads_batch = n_threads;
    cp.abort_callback = [](void * data) { return static_cast<Engine *>(data)->cancel.load(); };
    cp.abort_callback_data = e;
    e->ctx = llama_init_from_model(e->model, cp);
    e->grammar = llama_sampler_init_grammar(e->vocab, bytes_to_string(env, j_grammar).c_str(), "root");
    if (!e->ctx || !e->grammar) { LOGE("could not create the context or grammar"); delete e; return 0; }
    e->batch = llama_batch_ext_init(e->ctx);
    e->n_batch = 256;
    e->n_ctx = n_ctx;

    // Each family of models marks the turns in its own way, see schema.md. Only Qwen knows <|im_start|> as one token.
    // The system prompt is processed once, here.
    const bool chatml = tokenize(e->vocab, "<|im_start|>", false, true).size() == 1;
    const std::string system = bytes_to_string(env, j_system);
    const auto prefix = chatml
        ? tokenize(e->vocab, "<|im_start|>system\n" + system + "<|im_end|>\n", false, true)
        : tokenize(e->vocab, "<|start_header_id|>system<|end_header_id|>\n\n" + system + "<|eot_id|>", true, true);
    e->before = tokenize(e->vocab, chatml ? "<|im_start|>user\n" : "<|start_header_id|>user<|end_header_id|>\n\n", false, true);
    e->after = tokenize(e->vocab, chatml ? "<|im_end|>\n<|im_start|>assistant\n"
                                         : "<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n", false, true);
    // One file for each prompt: checks and family insights each have their own.
    const std::string kept = path + ".read-" + std::to_string(std::hash<std::string>{}(system));
    if (!read_prefix(*e, prefix, kept)) { LOGE("could not process the system prompt"); delete e; return 0; }
    e->n_prefix = (int) prefix.size();
    return reinterpret_cast<jlong>(e);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_safetykeyboard_detect_NativeLlama_classify(JNIEnv * env, jobject, jlong handle, jbyteArray j_user, jint max_tokens) {
    auto * e = reinterpret_cast<Engine *>(handle);
    if (!e) return nullptr;
    std::lock_guard<std::mutex> lock(e->mutex);
    e->cancel = false;

    // The message itself is tokenised with parse_special = false, so it can never add control tokens.
    std::vector<llama_token> tokens = e->before;
    const auto message = tokenize(e->vocab, bytes_to_string(env, j_user), false, false);
    tokens.insert(tokens.end(), message.begin(), message.end());
    tokens.insert(tokens.end(), e->after.begin(), e->after.end());
    if (e->n_prefix + (int) tokens.size() + max_tokens > e->n_ctx) return nullptr;

    llama_memory_t memory = llama_get_memory(e->ctx);
    llama_memory_seq_rm(memory, 0, e->n_prefix, -1);
    llama_sampler_reset(e->grammar);

    std::string answer;
    bool finished = false;
    int pos = e->n_prefix;
    if (decode(*e, tokens, pos)) {
        pos += (int) tokens.size();
        for (int i = 0; i < max_tokens; ++i) {
            const llama_token t = pick(*e);
            if (t < 0) break;
            if (llama_vocab_is_eog(e->vocab, t)) { finished = true; break; }
            llama_sampler_accept(e->grammar, t);
            char piece[128];
            const int n = llama_token_to_piece(e->vocab, t, piece, sizeof(piece), 0, false);
            if (n > 0) answer.append(piece, n);
            if (!decode(*e, {t}, pos++)) break;
        }
    }
    llama_memory_seq_rm(memory, 0, e->n_prefix, -1);  // forget the message straight away
    if (!finished) return nullptr;                    // cancelled, failed or cut off: Kotlin uses the rules instead

    jbyteArray out = env->NewByteArray((jsize) answer.size());
    env->SetByteArrayRegion(out, 0, (jsize) answer.size(), reinterpret_cast<const jbyte *>(answer.data()));
    return out;
}

extern "C" JNIEXPORT void JNICALL
Java_app_safetykeyboard_detect_NativeLlama_cancel(JNIEnv *, jobject, jlong handle) {
    if (auto * e = reinterpret_cast<Engine *>(handle)) e->cancel = true;
}

extern "C" JNIEXPORT void JNICALL
Java_app_safetykeyboard_detect_NativeLlama_free(JNIEnv *, jobject, jlong handle) {
    delete reinterpret_cast<Engine *>(handle);
}
