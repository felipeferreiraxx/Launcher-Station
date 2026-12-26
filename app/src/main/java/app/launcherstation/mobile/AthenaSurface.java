package app.launcherstation.mobile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.*;
import android.view.*;
import static android.opengl.GLES20.*;
import static android.view.KeyEvent.*;
import java.nio.*;
import java.util.*;
import java.io.*;
import org.json.JSONArray;
import app.cash.quickjs.QuickJs;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Station's OpenGL adapter for authenticated Athena scripts, without a JS-to-Java bridge. */
@android.annotation.SuppressLint("ViewConstructor")
final class AthenaSurface extends GLSurfaceView implements GLSurfaceView.Renderer {
    private final AthenaDisc disc;
    private final Runnable failed;
    private Runnable ready;
    private final Map<String,Tex> textures=new HashMap<>();
    private final Map<String,Mesh> meshes=new HashMap<>();
    private QuickJs vm;
    private volatile int input,axis;
    private int buttons,touch,hat;
    private int prog,mvp,texMode;
    private boolean broken;
    private final float[] p=new float[16],v=new float[16],m=new float[16],pv=new float[16],matrix=new float[16];
    private final FloatBuffer quad=buffer(new float[48]);
    private long last;
    private JSONArray frame;
    AthenaSurface(Context context,AthenaDisc image,Runnable onError,Runnable onReady){
        super(context);disc=image;failed=onError;ready=onReady;
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8,8,8,8,16,0);setPreserveEGLContextOnPause(true);
        setRenderer(this);setContentDescription("Station • Modo de compatibilidade");
    }
    private static FloatBuffer buffer(float[] a){
        FloatBuffer b=ByteBuffer.allocateDirect(a.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(a);b.rewind();return b;
    }
    private void send(){input=buttons|touch|hat;}
    void virtual(int mask){
        touch=((mask&512)!=0?1:0)|((mask&4)!=0?2:0)|((mask&8)!=0?4:0);send();
    }
    void resetInput(){axis=touch=hat=buttons=0;send();}
    boolean key(int k,boolean pressed){
        int bit;
        switch(k){
            case KEYCODE_BUTTON_A:case KEYCODE_K:case KEYCODE_ENTER:case KEYCODE_SPACE:case KEYCODE_W:case KEYCODE_DPAD_UP:bit=1;break;
            case KEYCODE_A:case KEYCODE_DPAD_LEFT:bit=2;break;
            case KEYCODE_D:case KEYCODE_DPAD_RIGHT:bit=4;break;
            default:return false;
        }
        if(pressed)buttons|=bit;else buttons&=~bit;send();return true;
    }
    void stick(MotionEvent e){
        float x=e.getAxisValue(MotionEvent.AXIS_X);axis=Math.abs(x)<.25f?0:Math.round(127*x);
        float h=e.getAxisValue(MotionEvent.AXIS_HAT_X);
        hat=(h<-.5f?2:h>.5f?4:0)|(e.getAxisValue(MotionEvent.AXIS_RTRIGGER)>.4?1:0);send();
    }
    private static int shader(int type,String body){
        int s=glCreateShader(type);glShaderSource(s,body);glCompileShader(s);
        int[] ok=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException("shader");return s;
    }
    private void fail(Throwable error){
        if(broken)return;
        android.util.Log.w("Station","Falha no modo de compatibilidade: "+error.getClass().getSimpleName());
        broken=true;post(failed);
    }
    public void onSurfaceCreated(GL10 gl,EGLConfig config){
        try{
            textures.clear();meshes.clear();
            prog=glCreateProgram();
            glAttachShader(prog,shader(GL_VERTEX_SHADER,"uniform mat4 m; attribute vec3 pos; attribute vec2 uv; attribute vec3 color; varying vec2 t; varying vec3 c; void main(){gl_Position=m*vec4(pos,1.); t=uv;c=color;}"));
            glAttachShader(prog,shader(GL_FRAGMENT_SHADER,"precision mediump float; varying vec2 t; varying vec3 c; uniform sampler2D img; uniform float mode; void main(){vec4 a=mode>0.5?texture2D(img,t):vec4(1.);if(a.a<0.01)discard; gl_FragColor=a*vec4(c,1.);}"));
            glBindAttribLocation(prog,0,"pos");glBindAttribLocation(prog,1,"uv");glBindAttribLocation(prog,2,"color");
            glLinkProgram(prog);glUseProgram(prog);
            mvp=glGetUniformLocation(prog,"m");texMode=glGetUniformLocation(prog,"mode");
            for(int i=0;i<3;i++)glEnableVertexAttribArray(i);
            glClearColor(.085f,.4f,.79f,1);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
            if(vm==null){
                String api;
                try(InputStream stream=getResources().openRawResource(R.raw.athena);
                    Scanner scanner=new Scanner(stream,"UTF-8")){api=scanner.useDelimiter("\\A").next();}
                vm=QuickJs.create();vm.evaluate(api+"\n"+disc.module()+"\n;void 0;","disc.js");
                vm.evaluate("stationFrame(0,0)");
            }
            last=0;
        }catch(Exception|LinkageError e){fail(e);}
    }
    public void onSurfaceChanged(GL10 gl,int w,int h){
        glViewport(0,0,w,h);Matrix.perspectiveM(p,0,54,w/(float)Math.max(h,1),.5f,1200f);
    }
    private final class Tex{
        final int id,w,h;
        Tex(String name){
            byte[] data=disc.entries.get("racer/"+name);
            Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length);w=b.getWidth();h=b.getHeight();
            int[] a=new int[1];glGenTextures(1,a,0);id=a[0];glBindTexture(GL_TEXTURE_2D,id);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GL_TEXTURE_2D,0,b,0);b.recycle();
        }
    }
    private Tex tex(String name){
        Tex t=textures.get(name);if(t==null){t=new Tex(name);textures.put(name,t);}return t;
    }
    private static float[] vector(String[] s,int dim){
        float[] result=new float[dim];for(int i=0;i<dim;i++)result[i]=Float.parseFloat(s[i+1]);return result;
    }
    private final class Mesh{
        FloatBuffer data;
        Tex map;
        Mesh(String file){
            Map<String,float[]> colors=new HashMap<>();
            String key="";
            for(String line:disc.text("racer/"+file.replace(".obj",".mtl")).split("\n")){
                String[] a=line.trim().split(" +");
                if(a[0].equals("newmtl"))key=a[1];
                else if(a[0].equals("Kd"))colors.put(key,vector(a,3));
                else if(a[0].equals("map_Kd"))map=tex(a[1]);
            }
            List<float[]> xyz=new ArrayList<>(),uv=new ArrayList<>(),normals=new ArrayList<>();
            String[] lines=disc.text("racer/"+file).split("\n");
            int count=0;for(String line:lines)if(line.startsWith("f "))count++;
            float[] verts=new float[count*24];int off=0;
            float[] rgb={1,1,1};
            for(String line:lines){
                if(line.isEmpty())continue;
                String[] a=line.trim().split(" +");
                switch(a[0]){
                    case "v":xyz.add(vector(a,3));break;
                    case "vt":uv.add(vector(a,2));break;
                    case "vn":normals.add(vector(a,3));break;
                    case "usemtl":if(colors.containsKey(a[1]))rgb=colors.get(a[1]);break;
                    case "f":
                        for(int i=1;i<=3;i++){
                            String[] ids=a[i].split("/");
                            float[] pt=xyz.get(Integer.parseInt(ids[0])-1);
                            float[] t=uv.get(Integer.parseInt(ids[1])-1);
                            float[] normal=normals.get(Integer.parseInt(ids[2])-1);
                            for(float component:pt)verts[off++]=component;
                            verts[off++]=t[0];verts[off++]=1-t[1];
                            float light=.56f+.44f*Math.max(0,.37f*normal[0]+.82f*normal[1]+.42f*normal[2]);
                            for(float channel:rgb)verts[off++]=map==null?Math.min(1,channel*light+.045f):1;
                        }
                }
            }
            data=buffer(verts);
        }
    }
    private void draw(FloatBuffer buf,Tex t){
        glUniformMatrix4fv(mvp,1,false,matrix,0);
        glUniform1f(texMode,t==null?0:1);if(t!=null)glBindTexture(GL_TEXTURE_2D,t.id);
        buf.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,32,buf);
        buf.position(3);glVertexAttribPointer(1,2,GL_FLOAT,false,32,buf);
        buf.position(5);glVertexAttribPointer(2,3,GL_FLOAT,false,32,buf);
        glDrawArrays(GL_TRIANGLES,0,buf.capacity()/8);
    }
    private static float n(JSONArray a,int i)throws Exception{return (float)a.getDouble(i);}
    private static final int[] CORNERS={0,1,2,2,1,3};
    private void sprite(JSONArray a)throws Exception{
        Tex t=tex(a.getString(1));
        glDisable(GL_DEPTH_TEST);glEnable(GL_BLEND);
        Matrix.orthoM(matrix,0,0,640,448,0,-1,1);
        float w=n(a,4)==0?t.w:n(a,4),h=n(a,5)==0?t.h:n(a,5);
        quad.clear();
        for(int i:CORNERS){
            boolean right=(i&1)!=0,bottom=(i&2)!=0;
            quad.put(n(a,2)+(right?w:0)).put(n(a,3)+(bottom?h:0)).put(0);
            quad.put(right?(n(a,8)==0?1:n(a,8)/t.w):n(a,6)/t.w);
            quad.put(bottom?(n(a,9)==0?1:n(a,9)/t.h):n(a,7)/t.h);
            quad.put(1).put(1).put(1);
        }
        draw(quad,t);
    }
    public void onDrawFrame(GL10 gl){
        if(broken||vm==null)return;
        try{
            long now=System.nanoTime();
            if(frame==null||now-last>=15800000){
                last=now;
                frame=new JSONArray((String)vm.evaluate("stationFrame("+input+","+axis+")"));
            }
            glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
            for(int i=0;i<frame.length();i++){
                JSONArray a=frame.getJSONArray(i);
                switch(a.getString(0)){
                    case "view":
                        float x=n(a,1),y=n(a,2),z=n(a,3);
                        Matrix.setLookAtM(v,0,x,y,z+30,x,y-4,z,0,1,0);
                        Matrix.multiplyMM(pv,0,p,0,v,0);break;
                    case "mesh":
                        glEnable(GL_DEPTH_TEST);glDisable(GL_BLEND);
                        String name=a.getString(1);
                        Mesh mesh=meshes.get(name);
                        if(mesh==null){mesh=new Mesh(name);meshes.put(name,mesh);}
                        Matrix.setIdentityM(m,0);Matrix.translateM(m,0,n(a,2),n(a,3),n(a,4));
                        Matrix.rotateM(m,0,(float)Math.toDegrees(n(a,5)),0,1,0);
                        Matrix.multiplyMM(matrix,0,pv,0,m,0);draw(mesh.data,mesh.map);break;
                    case "image":sprite(a);break;
                }
            }
            if(ready!=null){post(ready);ready=null;}
        }catch(Exception|LinkageError e){fail(e);}
    }
    void dispose(){queueEvent(()->{if(vm!=null){vm.close();vm=null;}});}
}
