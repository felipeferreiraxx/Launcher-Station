#include "StationRender.h"
#include <cassert>
#include <initializer_list>
#include <cstdio>
int main() {
    int checks = 0;
    for (int x = 0; x < 2048; ++x) {
        for(int w : {0,1,2,3,7,11,127,320,480,511,512,640,1024}) {
            const int scaled = station::extent(x,w);
            assert(scaled == (w ? (x + w - 1) / 2 - x / 2 + 1 : 0));
            assert(!w || scaled > 0);
            ++checks;
        }
    }
    for(auto ms : {16,17,18,25,33,40,400,1100,3000}) {
        station::Pacing p;
        bool last = false;
        int skipped = 0;
        for(int i=1;i<=1200;++i) {
            bool draw = p.draw(true);
            assert(!p.draw(false));
            p.end(int64_t(i)*ms, draw ? 84 : 0);
            assert(!p.omit || !last);
            assert(p.omit == !draw);
            assert(!p.omit || !p.skip);
            last = p.omit;
            if(last) ++skipped;
            ++checks;
        }
        if(ms<=18 || ms>2000) assert(skipped==0);
        else assert(skipped>=500 && skipped<600);
        p.end(p.last+5000,0);
        assert(!p.skip);
        for(int i=0;i<1000;++i) {
            p.end(p.last+60, i%32);assert(!p.omit && !p.skip);++checks;
        }
    }
    std::printf("STATION_314_RENDER_OK checks=%d\n", checks);
}
