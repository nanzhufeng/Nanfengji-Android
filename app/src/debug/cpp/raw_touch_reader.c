#include <jni.h>
#include <linux/input.h>
#include <sys/ioctl.h>
#include <fcntl.h>
#include <poll.h>
#include <unistd.h>
#include <stdlib.h>
#include <stdint.h>
#include <time.h>

/* Read-only Type-B adapter. Never EVIOCGRAB, uinput, input injection or event writes. */
typedef struct {
    int fd, count, slot, max_x, max_y;
    int ids[32], x[32], y[32];
} Reader;

static void fail(JNIEnv *env, const char *message) {
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/io/IOException"), message);
}

static int slots(int fd, int code, int count, int *dest) {
    int values[33] = {0};
    values[0] = code;
    if (ioctl(fd, EVIOCGMTSLOTS((count + 1) * sizeof(int)), values) < 0) return -1;
    for (int i = 0; i < count; i++) dest[i] = values[i + 1];
    return 0;
}

JNIEXPORT jlong JNICALL Java_com_nanzhufeng_expensecapture_data_capture_input_NativeTouchReader_open(
    JNIEnv *env, jclass clazz, jstring path) {
    (void)clazz;
    const char *name = (*env)->GetStringUTFChars(env, path, NULL);
    if (!name) return 0;
    int fd = open(name, O_RDONLY | O_CLOEXEC | O_NONBLOCK);
    (*env)->ReleaseStringUTFChars(env, path, name);
    if (fd < 0) { fail(env, "Touch device unavailable"); return 0; }
    struct input_absinfo s, x, y;
    int clock_id = CLOCK_MONOTONIC;
    if (ioctl(fd, EVIOCGABS(ABS_MT_SLOT), &s) < 0 || s.minimum != 0 || s.maximum < 1 || s.maximum >= 32 ||
        ioctl(fd, EVIOCGABS(ABS_MT_POSITION_X), &x) < 0 || x.minimum != 0 || x.maximum <= 0 ||
        ioctl(fd, EVIOCGABS(ABS_MT_POSITION_Y), &y) < 0 || y.minimum != 0 || y.maximum <= 0 ||
        ioctl(fd, EVIOCSCLOCKID, &clock_id) < 0) {
        close(fd); fail(env, "Unsupported touch geometry or clock"); return 0;
    }
    Reader *r = calloc(1, sizeof(Reader));
    if (!r) { close(fd); fail(env, "Cannot allocate touch reader"); return 0; }
    r->fd = fd; r->count = s.maximum + 1; r->slot = s.value;
    r->max_x = x.maximum; r->max_y = y.maximum;
    if (r->slot < 0 || r->slot >= r->count || slots(fd, ABS_MT_TRACKING_ID, r->count, r->ids) < 0 ||
        slots(fd, ABS_MT_POSITION_X, r->count, r->x) < 0 || slots(fd, ABS_MT_POSITION_Y, r->count, r->y) < 0) {
        close(fd); free(r); fail(env, "Cannot snapshot touch slots"); return 0;
    }
    // Do not begin observing in the middle of another interaction.
    for (int i = 0; i < r->count; i++) if (r->ids[i] >= 0) {
        close(fd); free(r); fail(env, "Release fingers before activation"); return 0;
    }
    return (jlong)(intptr_t)r;
}

JNIEXPORT jintArray JNICALL Java_com_nanzhufeng_expensecapture_data_capture_input_NativeTouchReader_axes(
    JNIEnv *env, jclass clazz, jlong handle) {
    (void)clazz;
    Reader *r = (Reader *)(intptr_t)handle;
    jint values[] = {r->max_x, r->max_y};
    jintArray result = (*env)->NewIntArray(env, 2);
    if (result) (*env)->SetIntArrayRegion(env, result, 0, 2, values);
    return result;
}

JNIEXPORT jlongArray JNICALL Java_com_nanzhufeng_expensecapture_data_capture_input_NativeTouchReader_next(
    JNIEnv *env, jclass clazz, jlong handle) {
    (void)clazz;
    Reader *r = (Reader *)(intptr_t)handle;
    // Bound this call even if a noisy non-frame source continuously produces events.
    for (int n = 0; n < 512; n++) {
        struct pollfd p = {.fd = r->fd, .events = POLLIN};
        int ready = poll(&p, 1, n == 0 ? 250 : 0);
        if (ready == 0) return NULL;
        if (ready < 0 || !(p.revents & POLLIN)) { fail(env, "Touch reader disconnected"); return NULL; }
        struct input_event e;
        if (read(r->fd, &e, sizeof(e)) != sizeof(e)) { fail(env, "Incomplete touch event"); return NULL; }
        if (e.type == EV_ABS) {
            if (e.code == ABS_MT_SLOT) {
                if (e.value < 0 || e.value >= r->count) { fail(env, "Invalid touch slot"); return NULL; }
                r->slot = e.value;
            } else if (e.code == ABS_MT_TRACKING_ID) r->ids[r->slot] = e.value;
            else if (e.code == ABS_MT_POSITION_X) r->x[r->slot] = e.value;
            else if (e.code == ABS_MT_POSITION_Y) r->y[r->slot] = e.value;
        } else if (e.type == EV_SYN && e.code == SYN_DROPPED) {
            fail(env, "Touch stream dropped; reactivate after release"); return NULL;
        } else if (e.type == EV_SYN && e.code == SYN_REPORT) {
            jlong values[2 + 32 * 4];
            values[0] = (jlong)e.time.tv_sec * 1000 + e.time.tv_usec / 1000;
            values[1] = r->count;
            for (int i = 0; i < r->count; i++) {
                values[2 + i*4] = i; values[3 + i*4] = r->ids[i];
                values[4 + i*4] = r->x[i]; values[5 + i*4] = r->y[i];
            }
            jlongArray result = (*env)->NewLongArray(env, 2 + r->count * 4);
            if (result) (*env)->SetLongArrayRegion(env, result, 0, 2 + r->count * 4, values);
            return result;
        }
    }
    return NULL;
}

JNIEXPORT void JNICALL Java_com_nanzhufeng_expensecapture_data_capture_input_NativeTouchReader_close(
    JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    Reader *r = (Reader *)(intptr_t)handle;
    close(r->fd); free(r);
}
