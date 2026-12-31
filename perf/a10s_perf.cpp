/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

// Keeps the processor and the graphics above a clock floor:
//  - while the screen is touched, the floor of the performance profile (Settings > System >
//    Performance), sys.a10s.perf.active;
//  - while a game is open, the floor of the gaming level, sys.a10s.perf.game ("off" outside
//    of games; Game Mode in A10sParts sets it).
//
// WHY a service of our own: the A phones do this with a config file for Google's power HAL.
// This phone's power HAL is MediaTek's, in the ready vendor image. It boosts app starts
// (Android's LAUNCH hint), but it has nothing for touches and doesn't know the GAME mode.
//
// It only sets lower limits. The upper ones stay MediaTek's, and the kernel's heat
// protection wins over ours. With the Stock profile and no game it doesn't even open the
// touchscreen, it just waits for one of the two properties to change.
//
// The clocks are the chip's own steps, and A10sParts shows the same ones (PerfProfiles.java):
// keep them in step.

#define LOG_TAG "a10s_perf"

#include <android-base/file.h>
#include <android-base/logging.h>
#include <android-base/properties.h>
#include <android-base/unique_fd.h>
#include <fcntl.h>
#include <linux/input.h>
#include <poll.h>
#include <sys/eventfd.h>
#include <sys/ioctl.h>
#include <sys/system_properties.h>
#include <unistd.h>

#include <algorithm>
#include <chrono>
#include <string>
#include <thread>

using android::base::GetProperty;
using android::base::unique_fd;
using android::base::WriteStringToFile;
using Clock = std::chrono::steady_clock;
using std::chrono::milliseconds;

#ifndef ROOT
#define ROOT ""
#endif

namespace {

constexpr char kProfileProp[] = "sys.a10s.perf.active";
constexpr char kGameProp[] = "sys.a10s.perf.game";

// "<cluster> <kHz>", -1 = no limit. Cluster 0 is cpu0-3 (fast), 1 is cpu4-7. This policy is
// separate from the one MediaTek's power HAL writes to, so the two don't undo each other.
constexpr char kCpuMin[] = ROOT "/proc/ppm/policy/hard_userlimit_min_cpu_freq";
// The step to stay at or above: 0 = 650 MHz, 1 = 500 MHz, 2 = 400 MHz (the lowest, no limit)
constexpr char kGpuMin[] = ROOT "/sys/kernel/ged/hal/custom_boost_gpu_freq";
constexpr int kGpuNone = 2;

// A fling still scrolls after the finger has left the screen. The same time as on the A phones.
constexpr milliseconds kHold(650);
// A finger that rests without moving sends nothing. Let go after this long, the next
// movement takes the floor again. It also covers a lift that got lost with the screen off.
constexpr milliseconds kStill(10000);

struct Floor {
    int fast = -1;  // kHz, cpu0-3
    int slow = -1;  // kHz, cpu4-7
    int gpu = kGpuNone;

    bool operator==(const Floor& o) const {
        return fast == o.fast && slow == o.slow && gpu == o.gpu;
    }
    bool none() const { return *this == Floor(); }
};

Floor floorOf(const std::string& name) {
    if (name == "light") return {1351000, 948000, 2};
    if (name == "smooth") return {1484000, 1102000, 1};
    if (name == "fast") return {1750000, 1261000, 0};
    if (name == "max") return {2001000, 1500000, 0};
    return {};  // stock, off
}

Floor higher(const Floor& a, const Floor& b) {
    return {std::max(a.fast, b.fast), std::max(a.slow, b.slow), std::min(a.gpu, b.gpu)};
}

void write(const char* path, const std::string& value) {
    if (!WriteStringToFile(value, path)) PLOG(ERROR) << "Can't write " << value << " to " << path;
}

void apply(const Floor& f) {
    static Floor now;
    if (f == now) return;
    if (f.fast != now.fast) write(kCpuMin, "0 " + std::to_string(f.fast));
    if (f.slow != now.slow) write(kCpuMin, "1 " + std::to_string(f.slow));
    if (f.gpu != now.gpu) write(kGpuMin, std::to_string(f.gpu));
    now = f;
}

// Wakes the main loop each time the property changes.
void watch(const char* name, int event) {
    const prop_info* info;
    uint32_t serial = 0;
    while (!(info = __system_property_find(name))) {
        // Nobody has set it yet: wait for any property, then look again.
        __system_property_wait(nullptr, serial, &serial, nullptr);
    }
    // 0 is older than any real serial, so a value set in the meantime isn't missed.
    serial = 0;
    while (true) {
        __system_property_wait(info, serial, &serial, nullptr);
        eventfd_write(event, 1);
    }
}

#ifndef OPEN_TOUCHSCREEN
unique_fd openTouchscreen() {
    for (int i = 0; i < 32; i++) {
        const std::string path = "/dev/input/event" + std::to_string(i);
        unique_fd fd(open(path.c_str(), O_RDONLY | O_NONBLOCK | O_CLOEXEC));
        if (fd == -1) continue;
        unsigned char props[INPUT_PROP_CNT / 8 + 1] = {};
        unsigned char abs[ABS_CNT / 8 + 1] = {};
        ioctl(fd, EVIOCGPROP(sizeof(props)), props);
        ioctl(fd, EVIOCGBIT(EV_ABS, sizeof(abs)), abs);
        if ((props[INPUT_PROP_DIRECT / 8] & (1 << (INPUT_PROP_DIRECT % 8))) &&
            (abs[ABS_MT_POSITION_X / 8] & (1 << (ABS_MT_POSITION_X % 8)))) {
            LOG(INFO) << "Touchscreen: " << path;
            return fd;
        }
    }
    return {};
}
#else
unique_fd openTouchscreen() {
    return unique_fd(open(OPEN_TOUCHSCREEN, O_RDWR | O_NONBLOCK | O_CLOEXEC));
}
#endif

}  // namespace

int main() {
    unique_fd changed(eventfd(0, EFD_CLOEXEC | EFD_NONBLOCK));
    std::thread(watch, kProfileProp, changed.get()).detach();
    std::thread(watch, kGameProp, changed.get()).detach();

    unique_fd touch;
    Clock::time_point release;  // when the touch floor ends
    bool touching = false, fingers = false;
    Floor profile, game;

    while (true) {
        const Clock::time_point now = Clock::now();
        if (touching && now >= release) touching = false;
        apply(touching ? higher(profile, game) : game);

        int timeout = -1;
        if (touching) {
            const auto left = std::chrono::duration_cast<milliseconds>(release - now).count();
            timeout = static_cast<int>(left) + 1;
        }
        // The touchscreen isn't there yet: look again in a second.
        const bool wanted = !profile.none();
        if (wanted && touch == -1) touch = openTouchscreen();
        if (wanted && touch == -1) timeout = 1000;

        pollfd fds[] = {{changed.get(), POLLIN, 0}, {touch.get(), POLLIN, 0}};
        if (TEMP_FAILURE_RETRY(poll(fds, touch == -1 ? 1 : 2, timeout)) < 0) {
            PLOG(FATAL) << "poll";
        }

        if (fds[0].revents) {
            eventfd_t n;
            eventfd_read(changed, &n);
            const std::string p = GetProperty(kProfileProp, ""), g = GetProperty(kGameProp, "");
            profile = floorOf(p);
            game = floorOf(g);
            LOG(INFO) << "Profile " << p << ", game " << g;
            if (profile.none()) {
                touch.reset();
                touching = fingers = false;
            }
        }
        if (touch != -1 && fds[1].revents) {
            input_event ev[64];
            const ssize_t n = TEMP_FAILURE_RETRY(read(touch, ev, sizeof(ev)));
            if (n < 0 && errno != EAGAIN) {
                PLOG(WARNING) << "The touchscreen went away";
                touch.reset();
                touching = fingers = false;
                continue;
            }
            for (ssize_t i = 0; i < n / static_cast<ssize_t>(sizeof(ev[0])); i++) {
                if (ev[i].type == EV_KEY && ev[i].code == BTN_TOUCH) fingers = ev[i].value != 0;
            }
            if (n > 0) {
                touching = true;
                release = Clock::now() + (fingers ? kStill : kHold);
            }
        }
    }
}
