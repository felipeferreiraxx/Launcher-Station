// Station compatibility layer for a verified Athena module. No host I/O.
const noop=()=>{}, mode={}, cmds=[];
class Vector4 { constructor(x,y,z,w){this.x=x;this.y=y;this.z=z;this.w=w;} }
function plus(a,b){return a instanceof Vector4?new Vector4(a.x+b.x,a.y+b.y,a.z+b.z,a.w+b.w):a+b;}
class Font{print(){}}
const System={getCPUInfo:()=>({RAMSize:33554432}),getMemoryStats:()=>({used:0})};
const Color={new:(r,g,b)=>[r,g,b]},os={chdir:noop},Lights={new:noop,set:noop};
const Screen={setVSync:noop,getMode:()=>mode,setMode:noop,initBuffers:noop,clear:noop};
const Camera={position:noop,update:noop,target:(x,y,z)=>cmds.push(['view',x,y,z])};
const Render={init:noop,setView:noop};
const input={lx:0,ly:0,rx:0,ry:0,keys:0,update:noop,pressed:b=>(input.keys&b)!==0};
const Pads={get:()=>input,CROSS:1,LEFT:2,RIGHT:4,L2:8,R2:16};
class RenderData {constructor(file){this.file=file;}}
class RenderObject {
 constructor(data){this.data=data;this.position={x:0,y:0,z:0};this.rotation={x:0,y:0,z:0};}
 render(){const p=this.position;cmds.push(['mesh',this.data.file,p.x,p.y,p.z,this.rotation.y]);}
}
class Image{
 constructor(file){this.file=file;this.width=0;this.height=0;}
 draw(x,y){cmds.push(['image',this.file,x,y,this.width,this.height,this.startx||0,this.starty||0,this.endx||0,this.endy||0]);}
}
function stationFrame(keys,axis){
 input.keys=keys;input.lx=axis;cmds.length=0;
 if(task.next().done)throw Error('end');
 return JSON.stringify(cmds);
}
