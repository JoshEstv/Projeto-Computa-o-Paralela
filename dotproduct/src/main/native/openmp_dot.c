#include "joshuan_dotproduct_OpenMpDotProduct.h"
#include <omp.h>
#include <stdlib.h>

JNIEXPORT jdouble JNICALL Java_joshuan_dotproduct_OpenMpDotProduct_multiplyAdd(
        JNIEnv *env, jobject self, jdoubleArray a, jdoubleArray b, jint threads) {
    (void) self;
    jsize length = (*env)->GetArrayLength(env, a);
    if (length == 0) {
        return 0.0;
    }

    const jdouble *pa = (*env)->GetPrimitiveArrayCritical(env, a, NULL);
    if (pa == NULL) {
        return 0.0;
    }
    const jdouble *pb = (*env)->GetPrimitiveArrayCritical(env, b, NULL);
    if (pb == NULL) {
        (*env)->ReleasePrimitiveArrayCritical(env, a, (void *) pa, JNI_ABORT);
        return 0.0;
    }

    omp_set_dynamic(0);
    omp_set_num_threads((int) threads);

    double sum = 0.0;
    #pragma omp parallel for reduction(+:sum) schedule(static)
    for (jsize i = 0; i < length; i++) {
        sum += pa[i] * pb[i];
    }

    (*env)->ReleasePrimitiveArrayCritical(env, b, (void *) pb, JNI_ABORT);
    (*env)->ReleasePrimitiveArrayCritical(env, a, (void *) pa, JNI_ABORT);
    return sum;
}
