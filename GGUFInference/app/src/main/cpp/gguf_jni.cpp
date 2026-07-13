#include <jni.h>
#include <string>
#include <vector>
#include <android/log.h>
#include "llama.h"

#define LOG_TAG "GGUFInference"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

struct ModelContext {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    const llama_vocab* vocab = nullptr;
    llama_sampler* smpl = nullptr;
    int n_ctx;
    bool use_gpu;
};

static std::string jstringToString(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_gguf_inference_NativeLib_loadModel(JNIEnv* env, jclass, jstring modelPath, jboolean useGpu) {
    std::string path = jstringToString(env, modelPath);
    LOGI("Loading model: %s (GPU=%d)", path.c_str(), useGpu);

    auto* mc = new ModelContext();
    mc->use_gpu = useGpu;

    llama_backend_init();

    llama_model_params model_params = llama_model_default_params();
    if (useGpu) {
        model_params.n_gpu_layers = 999;
    } else {
        model_params.n_gpu_layers = 0;
    }

    mc->model = llama_model_load_from_file(path.c_str(), model_params);
    if (!mc->model) {
        delete mc;
        LOGE("Failed to load model from %s", path.c_str());
        env->ThrowNew(env->FindClass("java/lang/RuntimeException"),
                      ("Failed to load model: " + path).c_str());
        return 0;
    }

    mc->vocab = llama_model_get_vocab(mc->model);
    mc->n_ctx = 2048;

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = mc->n_ctx;
    ctx_params.n_batch = 512;
    ctx_params.n_threads = 4;
    ctx_params.n_threads_batch = 4;

    mc->ctx = llama_init_from_model(mc->model, ctx_params);
    if (!mc->ctx) {
        llama_model_free(mc->model);
        delete mc;
        LOGE("Failed to create context");
        env->ThrowNew(env->FindClass("java/lang/RuntimeException"), "Failed to create context");
        return 0;
    }

    auto sparams = llama_sampler_chain_default_params();
    mc->smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(mc->smpl, llama_sampler_init_greedy());

    LOGI("Model loaded successfully");
    return reinterpret_cast<jlong>(mc);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_gguf_inference_NativeLib_generate(JNIEnv* env, jclass, jlong ptr, jstring prompt) {
    auto* mc = reinterpret_cast<ModelContext*>(ptr);
    if (!mc || !mc->ctx || !mc->model) {
        env->ThrowNew(env->FindClass("java/lang/RuntimeException"), "Model not loaded");
        return nullptr;
    }

    std::string input = jstringToString(env, prompt);
    LOGI("Generating for prompt: %s", input.c_str());

    // Tokenize
    int n_tokens = input.length() + 128;
    std::vector<llama_token> tokens(n_tokens);
    n_tokens = llama_tokenize(mc->vocab, input.c_str(), input.length(), tokens.data(), tokens.size(), true, true);
    if (n_tokens < 0) {
        n_tokens = -n_tokens;
        tokens.resize(n_tokens);
        n_tokens = llama_tokenize(mc->vocab, input.c_str(), input.length(), tokens.data(), tokens.size(), true, true);
    }
    tokens.resize(n_tokens);

    // Generate
    std::string output;
    int n_ctx = llama_n_ctx(mc->ctx);
    int n_kv_req = n_tokens + 256;
    if (n_kv_req > n_ctx) {
        n_kv_req = n_ctx;
    }

    llama_kv_self_clear(mc->ctx);

    llama_batch batch = llama_batch_get_one(tokens.data(), n_tokens);
    if (llama_decode(mc->ctx, batch) != 0) {
        LOGE("Decode failed");
        return env->NewStringUTF("Decode failed");
    }

    int n_cur = batch.n_tokens;
    llama_token new_token_id;

    for (int i = 0; i < 256; i++) {
        new_token_id = llama_sampler_sample(mc->smpl, mc->ctx, -1);
        if (llama_vocab_is_eog(mc->vocab, new_token_id)) {
            break;
        }

        char buf[256];
        int n = llama_token_to_piece(mc->vocab, new_token_id, buf, sizeof(buf), 0, true);
        if (n < 0) { break; }
        output.append(buf, n);

        batch = llama_batch_get_one(&new_token_id, 1);
        if (llama_decode(mc->ctx, batch) != 0) {
            LOGE("Decode failed during generation");
            break;
        }
        n_cur++;
    }

    LOGI("Generated %d tokens", n_cur);
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_gguf_inference_NativeLib_freeModel(JNIEnv* env, jclass, jlong ptr) {
    auto* mc = reinterpret_cast<ModelContext*>(ptr);
    if (mc) {
        if (mc->smpl) llama_sampler_free(mc->smpl);
        if (mc->ctx) llama_free(mc->ctx);
        if (mc->model) llama_model_free(mc->model);
        llama_backend_free();
        delete mc;
        LOGI("Model freed");
    }
}