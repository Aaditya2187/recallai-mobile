#include <android/log.h>
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include "whisper.h"

#define TAG "RecallAI-STT"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

#define UNUSED(x) (void)(x)

JNIEXPORT jlong JNICALL
Java_ai_recallai_core_stt_WhisperNative_initContext(JNIEnv *env, jobject thiz, jstring model_path_str) {
    UNUSED(thiz);
    const char *model_path = (*env)->GetStringUTFChars(env, model_path_str, NULL);
    struct whisper_context *ctx = whisper_init_from_file_with_params(
        model_path, whisper_context_default_params());
    (*env)->ReleaseStringUTFChars(env, model_path_str, model_path);
    if (!ctx) {
        LOGE("Failed to load model: %s", model_path);
    }
    return (jlong) ctx;
}

JNIEXPORT void JNICALL
Java_ai_recallai_core_stt_WhisperNative_freeContext(JNIEnv *env, jobject thiz, jlong context_ptr) {
    UNUSED(env);
    UNUSED(thiz);
    whisper_free((struct whisper_context *) context_ptr);
}

JNIEXPORT jboolean JNICALL
Java_ai_recallai_core_stt_WhisperNative_fullTranscribe(
    JNIEnv *env, jobject thiz, jlong context_ptr, jint num_threads, jfloatArray audio_data) {
    UNUSED(thiz);
    struct whisper_context *ctx = (struct whisper_context *) context_ptr;
    jfloat *audio = (*env)->GetFloatArrayElements(env, audio_data, NULL);
    const jsize n_samples = (*env)->GetArrayLength(env, audio_data);

    struct whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = true;
    params.translate = false;
    params.language = "en";
    params.n_threads = num_threads;
    params.no_context = true;
    params.single_segment = false;
    params.token_timestamps = false;
    params.temperature = 0.0f;
    params.temperature_inc = 0.0f;

    const int rc = whisper_full(ctx, params, audio, n_samples);
    if (rc != 0) {
        LOGE("whisper_full failed with code %d (samples=%d)", rc, (int) n_samples);
    }
    (*env)->ReleaseFloatArrayElements(env, audio_data, audio, JNI_ABORT);
    return rc == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_ai_recallai_core_stt_WhisperNative_getSegmentCount(JNIEnv *env, jobject thiz, jlong context_ptr) {
    UNUSED(env);
    UNUSED(thiz);
    return whisper_full_n_segments((struct whisper_context *) context_ptr);
}

JNIEXPORT jstring JNICALL
Java_ai_recallai_core_stt_WhisperNative_getSegmentText(JNIEnv *env, jobject thiz, jlong context_ptr, jint index) {
    UNUSED(thiz);
    const char *text = whisper_full_get_segment_text((struct whisper_context *) context_ptr, index);
    return (*env)->NewStringUTF(env, text);
}

JNIEXPORT jlong JNICALL
Java_ai_recallai_core_stt_WhisperNative_getSegmentStartMs(JNIEnv *env, jobject thiz, jlong context_ptr, jint index) {
    UNUSED(env);
    UNUSED(thiz);
    return whisper_full_get_segment_t0((struct whisper_context *) context_ptr, index) * 10L;
}

JNIEXPORT jlong JNICALL
Java_ai_recallai_core_stt_WhisperNative_getSegmentEndMs(JNIEnv *env, jobject thiz, jlong context_ptr, jint index) {
    UNUSED(env);
    UNUSED(thiz);
    return whisper_full_get_segment_t1((struct whisper_context *) context_ptr, index) * 10L;
}

JNIEXPORT jstring JNICALL
Java_ai_recallai_core_stt_WhisperNative_getSystemInfo(JNIEnv *env, jobject thiz) {
    UNUSED(thiz);
    return (*env)->NewStringUTF(env, whisper_print_system_info());
}
