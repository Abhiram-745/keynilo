// Runs a safety model over a file of "id<TAB>user turn" lines exactly as the app's bridge does: same prompt, same grammar, greedy.
// Usage: classify MODEL SYSTEM_PROMPT_FILE GRAMMAR_FILE llama3|chatml THREADS < turns.tsv > answers.tsv
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <iostream>
#include <sstream>
#include <string>
#include <vector>
#include "llama.h"
static std::string slurp(const char * p) { std::ifstream f(p); std::stringstream s; s << f.rdbuf(); return s.str(); }
static std::vector<llama_token> tok(const llama_vocab * v, const std::string & s, bool bos, bool special) {
    int n = -llama_tokenize(v, s.data(), (int) s.size(), nullptr, 0, bos, special);
    std::vector<llama_token> out(n > 0 ? n : 0);
    if (n > 0) llama_tokenize(v, s.data(), (int) s.size(), out.data(), n, bos, special);
    return out;
}
int main(int argc, char ** argv) {
    if (argc < 6) { std::fprintf(stderr, "usage: %s model system grammar llama3|chatml threads\n", argv[0]); return 2; }
    llama_log_set([](ggml_log_level l, const char * t, void *) { if (l == GGML_LOG_LEVEL_ERROR) std::fputs(t, stderr); }, nullptr);
    llama_backend_init();
    auto mp = llama_model_default_params(); const char * gpu = std::getenv("CLASSIFY_GPU_LAYERS"); mp.n_gpu_layers = gpu ? std::atoi(gpu) : 0;  // the phone uses its processor
    llama_model * model = llama_model_load_from_file(argv[1], mp);
    if (!model) return 1;
    const llama_vocab * v = llama_model_get_vocab(model);
    auto cp = llama_context_default_params();
    cp.n_ctx = 1024; cp.n_batch = cp.n_ubatch = 256; cp.n_threads = cp.n_threads_batch = std::atoi(argv[5]);
    llama_context * ctx = llama_init_from_model(model, cp);
    llama_sampler * g = llama_sampler_init_grammar(v, slurp(argv[3]).c_str(), "root");
    if (!ctx || !g) return 1;
    std::string sys = slurp(argv[2]); while (!sys.empty() && sys.back() == '\n') sys.pop_back();
    const bool chatml = std::string(argv[4]) == "chatml";
    const auto prefix = tok(v, chatml ? "<|im_start|>system\n" + sys + "<|im_end|>\n" : "<|start_header_id|>system<|end_header_id|>\n\n" + sys + "<|eot_id|>", !chatml, true);
    const auto before = tok(v, chatml ? "<|im_start|>user\n" : "<|start_header_id|>user<|end_header_id|>\n\n", false, true);
    const auto after = tok(v, chatml ? "<|im_end|>\n<|im_start|>assistant\n" : "<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n", false, true);
    auto feed = [&](std::vector<llama_token> t) {
        for (size_t i = 0; i < t.size(); i += 256) if (llama_decode(ctx, llama_batch_get_one(t.data() + i, (int) std::min<size_t>(256, t.size() - i)))) return false;
        return true;
    };
    if (!feed(prefix)) return 1;
    const int n_vocab = llama_vocab_n_tokens(v);
    llama_memory_t mem = llama_get_memory(ctx);
    for (std::string line; std::getline(std::cin, line);) {
        const size_t tab = line.find('\t');
        auto t0 = std::chrono::steady_clock::now();
        if (!llama_memory_seq_rm(mem, 0, (int) prefix.size(), -1)) { std::fprintf(stderr, "this model cannot forget one message and keep the prompt\n"); return 3; }
        llama_sampler_reset(g);
        auto t = before; auto m = tok(v, line.substr(tab + 1), false, false);
        t.insert(t.end(), m.begin(), m.end()); t.insert(t.end(), after.begin(), after.end());
        std::string out; bool done = false;
        if (feed(t)) for (int i = 0; i < 96; ++i) {
            const float * l = llama_get_logits_ith(ctx, -1);
            llama_token best = (llama_token) (std::max_element(l, l + n_vocab) - l);
            llama_token_data one = {best, l[best], 0}; llama_token_data_array a = {&one, 1, -1, false};
            llama_sampler_apply(g, &a);
            if (!std::isfinite(one.logit)) {
                std::vector<llama_token_data> all(n_vocab); for (int k = 0; k < n_vocab; ++k) all[k] = {k, l[k], 0};
                llama_token_data_array c = {all.data(), all.size(), -1, false}; llama_sampler_apply(g, &c);
                best = std::max_element(all.begin(), all.end(), [](auto & x, auto & y) { return x.logit < y.logit; })->id;
            }
            if (llama_vocab_is_eog(v, best)) { done = true; break; }
            llama_sampler_accept(g, best);
            char p[128]; const int n = llama_token_to_piece(v, best, p, sizeof p, 0, false); if (n > 0) out.append(p, n);
            if (!feed({best})) break;
        }
        const long ms = (long) std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now() - t0).count();
        std::cout << line.substr(0, tab) << '\t' << ms << '\t' << (done ? out : "") << std::endl;
    }
}
