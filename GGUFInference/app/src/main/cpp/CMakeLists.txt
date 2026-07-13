cmake_minimum_required(VERSION 3.18)
project("ggufinference")

set(LLAMA_DIR /workspace/llama.cpp)

# Core ggml sources
set(GGML_SRCS
    ${LLAMA_DIR}/ggml/src/ggml.c
    ${LLAMA_DIR}/ggml/src/ggml-alloc.c
    ${LLAMA_DIR}/ggml/src/ggml-backend.cpp
    ${LLAMA_DIR}/ggml/src/ggml-backend-reg.cpp
    ${LLAMA_DIR}/ggml/src/ggml-quants.c
    ${LLAMA_DIR}/ggml/src/ggml-threading.cpp
    ${LLAMA_DIR}/ggml/src/ggml-opt.cpp
    ${LLAMA_DIR}/ggml/src/gguf.cpp
)

# CPU backend
set(GGML_CPU_SRCS
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu.c
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu-aarch64.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu-quants.c
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu-traits.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ggml-cpu-hbm.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/binary-ops.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/unary-ops.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/ops.cpp
    ${LLAMA_DIR}/ggml/src/ggml-cpu/vec.cpp
)

# llama.cpp sources
set(LLAMA_SRCS
    ${LLAMA_DIR}/src/llama.cpp
    ${LLAMA_DIR}/src/llama-vocab.cpp
    ${LLAMA_DIR}/src/llama-grammar.cpp
    ${LLAMA_DIR}/src/llama-sampling.cpp
    ${LLAMA_DIR}/src/llama-model.cpp
    ${LLAMA_DIR}/src/llama-model-loader.cpp
    ${LLAMA_DIR}/src/llama-context.cpp
    ${LLAMA_DIR}/src/llama-adapter.cpp
    ${LLAMA_DIR}/src/llama-arch.cpp
    ${LLAMA_DIR}/src/llama-batch.cpp
    ${LLAMA_DIR}/src/llama-chat.cpp
    ${LLAMA_DIR}/src/llama-cparams.cpp
    ${LLAMA_DIR}/src/llama-graph.cpp
    ${LLAMA_DIR}/src/llama-hparams.cpp
    ${LLAMA_DIR}/src/llama-impl.cpp
    ${LLAMA_DIR}/src/llama-io.cpp
    ${LLAMA_DIR}/src/llama-kv-cache.cpp
    ${LLAMA_DIR}/src/llama-memory.cpp
    ${LLAMA_DIR}/src/llama-mmap.cpp
    ${LLAMA_DIR}/src/llama-quant.cpp
    ${LLAMA_DIR}/src/unicode.cpp
    ${LLAMA_DIR}/src/unicode-data.cpp
    gguf_jni.cpp
)

add_library(ggufinference SHARED
    ${GGML_SRCS}
    ${GGML_CPU_SRCS}
    ${LLAMA_SRCS}
)

target_include_directories(ggufinference PRIVATE
    ${LLAMA_DIR}/include
    ${LLAMA_DIR}/src
    ${LLAMA_DIR}/ggml/include
    ${LLAMA_DIR}/ggml/src
    ${LLAMA_DIR}/ggml/src/ggml-cpu
)

target_compile_definitions(ggufinference PRIVATE
    GGML_USE_CPU=1
    GGML_USE_CPU_AARCH64=1
)

target_link_libraries(ggufinference
    log
    android
)

target_compile_options(ggufinference PRIVATE -O3 -pthread -Wno-unused-parameter -Wno-missing-field-initializers)