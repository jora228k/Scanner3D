#include <jni.h>
#include <string>
#include <thread>

extern "C" JNIEXPORT jstring JNICALL
Java_com_scanner3d_MainActivity_nativeInfo(JNIEnv *env, jobject) {
    std::string s = "C++ работает, потоков CPU: " +
                    std::to_string(std::thread::hardware_concurrency());
    return env->NewStringUTF(s.c_str());
}
