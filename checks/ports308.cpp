// Host verification using the same modified Play! sources and a recording receiver.
#include "PH_Generic.cpp"
#include <cstdio>
int main(){
  CPH_Generic pad;
  Receiver output;
  pad.m_interfaces.push_back(&output);
  for(int i=0;i<10000;i++){
    const int who=i%2;
    const int key=4+(i/2)%16;
    const int axis=i/32%4;
    pad.SetButtonState(key+20*who,true);
    pad.SetAxisState(axis+20*who,who?1.f:-1.f);
    pad.Update(nullptr);
    assert(output.axes[who][axis]==(who?255:0)&&output.axes[1-who][axis]==127);
    for(int p=0;p<2;p++)for(int j=4;j<20;j++)assert(output.keys[p][j]==(p==who&&j==key));
    pad.SetButtonState(key+20*who,false);
    pad.SetAxisState(axis+20*who,0);
    pad.SetButtonState(40,true);
    pad.SetAxisState(0xffffffff,1);
    pad.Update(nullptr);
    assert(!output.keys[who][key]&&output.axes[who][axis]==127);
  }
  puts("PLAY_PORTS_PASS 10000");
}