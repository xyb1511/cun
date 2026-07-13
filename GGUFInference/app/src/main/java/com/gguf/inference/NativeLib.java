package com.gguf.inference;

public class NativeLib {
    static {
        System.loadLibrary("ggufinference");
    }

    public static native long loadModel(String modelPath, boolean useGpu);
    public static native String generate(long ptr, String prompt);
    public static native void freeModel(long ptr);
}