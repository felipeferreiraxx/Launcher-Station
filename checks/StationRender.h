#pragma once
#include <atomic>
#include <cstdint>

// Used by the OpenGL worker only. Never change EE, IOP, audio or input timing.
// Do not drop DMA-only images, pause screens or two consecutive frames.
namespace station {
inline std::atomic<uint32_t> swaps{0};
inline std::atomic<uint32_t> omitted{0};
inline std::atomic<uint32_t> halfScale{0};
constexpr int extent(int start, int count) {
    return count <= 0 ? 0 : ((start + count + 1) / 2 - start / 2);
}
struct Pacing {
    int64_t last = -1;
    unsigned slow = 0, cooldown = 0, streak = 0;
    bool skip = false, blocked = false, omit = false;
    bool draw(bool drawing) {
        if(!drawing || !skip) return drawing;
        blocked = true;
        return false;
    }
    void end(int64_t now, unsigned draws) {
        const auto ms = last < 0 ? 0 : now - last;
        last = now;
        omit = blocked;
        blocked = false;
        if(ms <= 0 || ms > 2000) {
            slow = 0; cooldown = 0; streak = 0; skip = false;
            return;
        }
        if(skip) {
            skip = false;
            return;
        }
        if(cooldown) { --cooldown; return; }
        // Count only expensive scenes. After four dropped fields force two full
        // ones so both field parities remain live for interlaced renderers.
        if(draws < 32 || ms < 19) { slow = 0; streak = 0; return; }
        if(ms > 23 && slow < 4) ++slow;
        if(slow >= 2) {
            skip = true;
            if(++streak == 4) { cooldown = 1; streak = 0; }
        }
    }
};
}
