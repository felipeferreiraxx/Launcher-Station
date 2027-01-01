/* Original, silent diagnostic for the local PSP pair. No game data is embedded. */
#include <pspkernel.h>
#include <pspctrl.h>
#include <pspdisplay.h>
#include <pspdebug.h>
#include <pspnet.h>
#include <pspnet_adhoc.h>
#include <pspnet_adhocctl.h>
#include <psputility.h>
#include <string.h>
#include <stdint.h>
PSP_MODULE_INFO("Station Sprint",0,1,0);
PSP_MAIN_THREAD_ATTR(PSP_THREAD_ATTR_USER);
static const unsigned bg=0x21140b, cyan=0xffe13c, violet=0xff91cc, white=0xffffff;
static void box(int x,int y,int w,int h,unsigned c){
    volatile unsigned *v=(volatile unsigned *)0x44000000;
    for(int i=y;i<y+h;i++)for(int j=x;j<x+w;j++)v[i*512+j]=c;
}
static void runner(int y,int pos,int p){
    unsigned c=p==0?cyan:violet;
    box(24,y,432,44,0x392313);
    for(int j=0;j<10;j++)box(36+j*42,y+22,19,1,0x705334);
    for(int j=0;j<6;j++)box(431+j%2*5,y+4+j*6,5,6,white);
    int x=32+pos*3;
    box(x,y+11,36,22,c);box(x+11,y+7,12,30,c);box(x+14,y+13,10,18,bg);
    box(x-5,y+17,8,10,white);box(x+4,y+8,7,5,bg);box(x+4,y+31,7,5,bg);
}
static void label(int x,int y,unsigned c,const char *s){
    pspDebugScreenSetXY(x,y);pspDebugScreenSetTextColor(c);pspDebugScreenPuts(s);
}
typedef struct{int magic,seat,pos,seq;} Packet;
int main(void){
    pspDebugScreenInit();pspDebugScreenSetBackColor(bg);pspDebugScreenClear();
    box(0,0,480,4,cyan);label(4,3,white,"STATION    /    SPRINT                                  2P");
    label(4,6,cyan,"Conectando os dois PSP...");
    sceCtrlSetSamplingCycle(0);sceCtrlSetSamplingMode(PSP_CTRL_MODE_ANALOG);
    sceUtilityLoadModule(PSP_MODULE_NET_COMMON);sceUtilityLoadModule(PSP_MODULE_NET_ADHOC);
    sceNetInit(128*1024,42,4096,42,4096);
    sceNetAdhocInit();
    struct productStruct game={0,"STAN00308",{0}};
    unsigned char mac[8]={0}, dest[8]={255,255,255,255,255,255},from[8]={0};
    sceNetGetLocalEtherAddr(mac);
    int me=mac[5]==2?1:0;
    sceKernelDelayThread(me?1800000:650000);
    int init=sceNetAdhocctlInit(0x4000,0x30,&game);
    int connect=sceNetAdhocctlConnect("STATION");
    int sock=sceNetAdhocPdpCreate(mac,3208,16384,0);
    int state=0,count=0,age=500,pos[2]={0,0},frame=0;
    while(1){
        sceDisplayWaitVblankStart();
        SceCtrlData pad={0};sceCtrlPeekBufferPositive(&pad,1);
        if((pad.Buttons&(PSP_CTRL_CROSS|PSP_CTRL_RIGHT|PSP_CTRL_LEFT|PSP_CTRL_CIRCLE))&&pos[me]<118)pos[me]++;
        if(frame%3==0){
            sceNetAdhocctlGetState(&state);
            Packet data={308,me,pos[me],frame};
            if(state==1)sceNetAdhocPdpSend(sock,dest,3208,&data,sizeof(data),0,1);
            for(int n=0;n<8;n++){
                Packet p={0};int len=sizeof(p);unsigned short port;
                if(sceNetAdhocPdpRecv(sock,from,&port,&p,&len,0,1)<0)break;
                if(len==sizeof(p)&&p.magic==308&&p.seat==1-me&&p.pos>=0&&p.pos<=118){
                    pos[p.seat]=p.pos;count++;age=0;
                }
            }
        }
        if(frame%5==0){
            pspDebugScreenSetXY(4,6);pspDebugScreenSetTextColor(age<180?cyan:0x709bff);
            pspDebugScreenPrintf("J%d   /   %s    %04d pacotes     ",me+1,age<180?"AD HOC  CONECTADO":"Buscando a dupla ",count);
            label(4,10,cyan,  me==0?"J1    VOCE":"J1");
            label(4,20,violet,me==1?"J2    VOCE":"J2");
            runner(86,pos[0],0);runner(166,pos[1],1);
            if(age<180)label(4,30,white,"A ou direcional    /    Segure para acelerar             ");
            else{
                pspDebugScreenSetXY(4,30);
                pspDebugScreenPrintf("Rede %d    ID %x    Sala %x    PDP %x       ",state,init,connect,sock);
            }
        }
        age++;frame++;
    }
    return 0;
}