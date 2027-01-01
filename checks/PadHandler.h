#pragma once
#include <vector>
#include <functional>
using uint32=unsigned;using uint8=unsigned char;
namespace PS2 {struct CControllerInfo { enum BUTTON{MAX_BUTTONS=20};static bool IsAxis(BUTTON b){return b<4;} };}
struct Receiver{
 bool keys[2][20]={};int axes[2][4]={};
 void SetButtonState(int p,int i,bool down,uint8*){keys[p][i]=down;}
 void SetAxisState(int p,int i,uint8 value,uint8*){axes[p][i]=value;}
};
struct CPadHandler {
 using FactoryFunction=std::function<CPadHandler*()>;
 std::vector<Receiver*> m_interfaces;
 virtual void Update(uint8*)=0;
 virtual ~CPadHandler()=default;
};