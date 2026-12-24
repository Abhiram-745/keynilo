// JNI bridge for optional on-device screenshot vision checks (SmolVLM-500M-Instruct-Q8_0 + mmproj-Q8_0)
// using llama.cpp's libmtmd (pinned commit eab7ba7).
//
// Designed for low peak memory alongside the main text model:
//   * loads both files on demand with mmap (use_extra_bufts = false)
//   * transcribes visible text in one greedy pass
//   * frees model, projector, context and image memory before returning
//   * never logs image bytes, prompt text, or extracted text

#include <jni.h>
#include <algorithm>
#include <atomic>
#include <string>
#include <vector>

#include "llama.h"
#include "mtmd.h"
#include "mtmd-helper.h"

#ifdef __ANDROID__
#include <android/log.h>
#define VLOGE(...) __android_log_print(ANDROID_LOG_ERROR, "SafetyVision", __VA_ARGS__)
#else
#include <cstdio>
#define VLOGE(...) do { std::fprintf(stderr, __VA_ARGS__); std::fprintf(stderr, "\n"); } while (0)
#endif

namespace {

std::atomic<bool> g_cancel{false};

std::string jbytes_to_string(JNIEnv * env, jbyteArray arr) {
    const jsize len = env->GetArrayLength(arr);
    std::string out(len, '\0');
    if (len > 0) env->GetByteArrayRegion(arr, 0, len, reinterpret_cast<jbyte *>(&out[0]));
    return out;
}

bool decode_token(llama_context * ctx, llama_batch_ext * batch, llama_token token, llama_pos pos) {
    llama_batch_ext_clear(batch);
    const int32_t idx = llama_batch_ext_add_token(batch, 0, token);
    if (idx < 0 || !llama_batch_ext_set_pos(batch, idx, &pos)) return false;
    llama_batch_ext_set_output_logits(batch, idx, true);
    return llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
}

llama_token argmax(llama_context * ctx, const llama_vocab * vocab) {
    const float * logits = llama_get_logits_ith(ctx, -1);
    const int n_vocab = llama_vocab_n_tokens(vocab);
    llama_token best = 0;
    for (llama_token t = 1; t < n_vocab; ++t) {
        if (logits[t] > logits[best]) best = t;
    }
    return best;
}

struct VisionGuard {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    mtmd_context * mtmd = nullptr;
    llama_batch_ext * batch = nullptr;
    mtmd_bitmap * bitmap = nullptr;
    mtmd_input_chunks * chunks = nullptr;

    ~VisionGuard() {
        if (chunks) mtmd_input_chunks_free(chunks);
        if (bitmap) mtmd_bitmap_free(bitmap);
        if (batch) llama_batch_ext_free(batch);
        if (mtmd) mtmd_free(mtmd);
        if (ctx) llama_free(ctx);
        if (model) llama_model_free(model);
    }
};

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_app_safetykeyboard_vision_NativeVision_cancel(JNIEnv *, jobject) {
    g_cancel = true;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_safetykeyboard_vision_NativeVision_analyze(
        JNIEnv * env, jobject,
        jbyteArray j_model_path,
        jbyteArray j_mmproj_path,
        jbyteArray j_rgb24,
        jint width,
        jint height,
        jbyteArray j_prompt,
        jint n_threads,
        jint max_tokens) {
    if (width <= 0 || height <= 0 || max_tokens <= 0) return nullptr;
    const jsize expected_bytes = width * height * 3;
    if (env->GetArrayLength(j_rgb24) < expected_bytes) return nullptr;

    g_cancel = false;
    llama_log_set([](ggml_log_level level, const char * text, void *) {
        if (level == GGML_LOG_LEVEL_ERROR) VLOGE("%s", text);
    }, nullptr);
    llama_backend_init();

    VisionGuard g;

    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.use_extra_bufts = false;  // keep weights mapped so Android can reclaim pages under pressure
    g.model = llama_model_load_from_file(jbytes_to_string(env, j_model_path).c_str(), mp);
    if (!g.model) { VLOGE("could not load vision base model"); return nullptr; }

    mtmd_context_params vp = mtmd_context_params_default();
    vp.use_gpu = false;
    vp.print_timings = false;
    vp.warmup = false;
    vp.n_threads = std::max(1, n_threads);
    vp.image_max_tokens = 512;
    vp.media_marker = mtmd_default_marker();
    g.mtmd = mtmd_init_from_file(jbytes_to_string(env, j_mmproj_path).c_str(), g.model, vp);
    if (!g.mtmd || !mtmd_support_vision(g.mtmd)) { VLOGE("could not load vision projector"); return nullptr; }

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = 1536;
    cp.n_batch = 256;
    cp.n_ubatch = 256;
    cp.n_threads = std::max(1, n_threads);
    cp.n_threads_batch = std::max(1, n_threads);
    cp.abort_callback = [](void *) { return g_cancel.load(); };
    g.ctx = llama_init_from_model(g.model, cp);
    if (!g.ctx) { VLOGE("could not create vision context"); return nullptr; }
    g.batch = llama_batch_ext_init(g.ctx);
    if (!g.batch) { VLOGE("could not init vision batch"); return nullptr; }

    std::vector<unsigned char> rgb(expected_bytes);
    env->GetByteArrayRegion(j_rgb24, 0, expected_bytes, reinterpret_cast<jbyte *>(rgb.data()));
    g.bitmap = mtmd_bitmap_init(static_cast<uint32_t>(width), static_cast<uint32_t>(height), rgb.data());
    if (!g.bitmap) { VLOGE("could not build image bitmap"); return nullptr; }

    const std::string prompt = jbytes_to_string(env, j_prompt);
    // The SmolVLM chat template already supplies its beginning-of-sequence token.
    const mtmd_input_text input = { prompt.c_str(), prompt.size(), false, true };
    const mtmd_bitmap * bitmaps[1] = { g.bitmap };
    g.chunks = mtmd_input_chunks_init();
    if (mtmd_tokenize(g.mtmd, g.chunks, &input, bitmaps, 1) != 0) {
        VLOGE("could not tokenize vision prompt");
        return nullptr;
    }

    llama_pos n_past = 0;
    if (mtmd_helper_eval_chunks(g.mtmd, g.ctx, g.chunks, 0, 0, 256, true, &n_past) != 0) {
        VLOGE("could not evaluate vision chunks");
        return nullptr;
    }

    const llama_vocab * vocab = llama_model_get_vocab(g.model);
    std::string answer;
    // The model often stops after the first lines, such as the sender's name. Then it gets a new line, and it goes on
    // with the message. A longer answer is let be: after that it would only start to talk about the picture.
    constexpr size_t SHORT_ANSWER = 160;
    constexpr int MAX_NUDGES = 3;
    llama_token new_line = LLAMA_TOKEN_NULL;
    if (llama_tokenize(vocab, "\n", 1, &new_line, 1, false, false) != 1) new_line = LLAMA_TOKEN_NULL;
    int nudges = 0;
    for (int i = 0; i < max_tokens && n_past < cp.n_ctx; ++i) {
        if (g_cancel.load()) break;
        llama_token tok = argmax(g.ctx, vocab);
        if (tok < 0) break;
        if (llama_vocab_is_eog(vocab, tok)) {
            if (new_line == LLAMA_TOKEN_NULL || answer.size() >= SHORT_ANSWER) break;
            tok = new_line;
            if (++nudges >= MAX_NUDGES) new_line = LLAMA_TOKEN_NULL;
        }
        char piece[128];
        const int n = llama_token_to_piece(vocab, tok, piece, sizeof(piece), 0, false);
        if (n > 0) answer.append(piece, n);
        if (answer.find("<end_of_utterance>") != std::string::npos) {
            answer.erase(answer.find("<end_of_utterance>"));
            break;
        }
        if (!decode_token(g.ctx, g.batch, tok, n_past++)) break;
    }

    jbyteArray out = env->NewByteArray(static_cast<jsize>(answer.size()));
    if (!answer.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(answer.size()), reinterpret_cast<const jbyte *>(answer.data()));
    }
    return out;
}
