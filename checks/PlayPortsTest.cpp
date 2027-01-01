// Build against the patched Play! 0.72 handler and Framework headers.
#include "PH_Generic.h"
#include <cassert>
#include <cstdio>
#include <random>
struct Capture : CPadInterface {
    bool buttons[2][20]{};
    uint8 axes[2][4]{};
    void SetButtonState(unsigned int p,PS2::CControllerInfo::BUTTON k,bool v,uint8*) override {
        assert(p<2&&k>=4&&k<20); buttons[p][k]=v;
    }
    void SetAxisState(unsigned int p,PS2::CControllerInfo::BUTTON k,uint8 v,uint8*) override {
        assert(p<2&&k<4); axes[p][k]=v;
    }
    void GetVibration(unsigned int,uint8&,uint8&) override {}
};
int main(){
    CPH_Generic pad;
    Capture seen,expected;
    pad.InsertListener(&seen);
    std::mt19937 rng(21678);
    for(int i=0;i<20000;i++){
        for(int p=0;p<2;p++){
            for(int k=4;k<20;k++)pad.SetButtonState(20*p+k,expected.buttons[p][k]=rng()%2);
            for(int k=0;k<4;k++){
                int v=int(rng()%3)-1;
                pad.SetAxisState(20*p+k,float(v));
                expected.axes[p][k]=uint8((v+1)*255/2);
            }
        }
        pad.SetButtonState(40,true);pad.SetAxisState(40,1);
        pad.Update(nullptr);
        for(int p=0;p<2;p++){
            for(int k=4;k<20;k++)assert(seen.buttons[p][k]==expected.buttons[p][k]);
            for(int k=0;k<4;k++)assert(seen.axes[p][k]==expected.axes[p][k]);
        }
    }
    puts("Play! 0.72 two ports OK: 20000 simultaneous samples, 800000 comparisons");
}
