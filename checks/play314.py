"""Opt-in mobile GL path for the pinned Play! build. No game-specific binary edits."""
from pathlib import Path
import shutil
root=Path("Source")
header="gs/GSH_OpenGL/GSH_OpenGL.h"
gl="gs/GSH_OpenGL/GSH_OpenGL.cpp"
jni="ui_android/NativeInterop.cpp"
shutil.copyfile(Path(__file__).with_name("StationRender.h"),root/"StationRender.h")
def edit(name,old,new,count=1):
    path=root/name
    s=path.read_text()
    if s.count(old)!=count:raise ValueError(f"Unexpected {name}: {old} count={s.count(old)}")
    path.write_text(s.replace(old,new))

name='RegisterPreferenceBoolean("station.glsafe", false);'
edit("PS2VM.cpp",name,name+'\n\tCAppConfig::GetInstance().RegisterPreferenceBoolean("station.fast", false);')
edit(jni,'#include "ui_shared/StatsManager.h"', '''#include "ui_shared/StatsManager.h"
#include "../StationRender.h"

// No access to the VM or GL context from the Android UI thread.
extern "C" JNIEXPORT jlong JNICALL Java_com_virtualapplications_play_NativeInterop_renderCounters(JNIEnv*, jclass)
{
    return (static_cast<jlong>(station::swaps.load(std::memory_order_relaxed) & 0x7FFFFFFF) << 32)
         | station::omitted.load(std::memory_order_relaxed);
}
extern "C" JNIEXPORT jint JNICALL Java_com_virtualapplications_play_NativeInterop_internalScale(JNIEnv*, jclass)
{
    return station::halfScale.load(std::memory_order_relaxed) ? 50 : 100;
}''')
edit("ui_android/GSH_OpenGLAndroid.cpp",'#include "AppConfig.h"','#include "AppConfig.h"\n#include "../StationRender.h"')
edit("ui_android/GSH_OpenGLAndroid.cpp","eglSwapBuffers(m_display, m_surface);","if(eglSwapBuffers(m_display, m_surface) == EGL_TRUE) station::swaps.fetch_add(1, std::memory_order_relaxed);")
edit(header,'#include "../GSHandler.h"','#include "../GSHandler.h"\n#include "../../StationRender.h"')
edit(gl,'#include <stdio.h>','#include <stdio.h>\n#include <chrono>')
edit(header,'unsigned int m_fbScale = 1;', '''float m_fbScale = 1.0f;
    bool m_stationFast = false;
    station::Pacing m_stationPace;
    unsigned m_vertexCursor = 0;
    unsigned m_vertexCapacity = 0;
    bool m_stationUboBound = false;''')
edit(header,'uint32, uint32, uint32, uint32, uint32, bool);','uint32, uint32, uint32, uint32, float, bool);',2)
edit(header,'ResolveFramebufferMultisample(const FramebufferPtr&, uint32);','ResolveFramebufferMultisample(const FramebufferPtr&, float);')
edit(gl,'uint32 scale, bool multisampled)','float scale, bool multisampled)',2)
edit(gl,'ResolveFramebufferMultisample(const FramebufferPtr& framebuffer, uint32 scale)','ResolveFramebufferMultisample(const FramebufferPtr& framebuffer, float scale)')
edit(gl,'return m_fbScale;', 'return m_fbScale < 1.0f ? 1 : static_cast<int>(m_fbScale);')
pref='m_fbScale = CAppConfig::GetInstance().GetPreferenceInteger(PREF_CGSH_OPENGL_RESOLUTION_FACTOR);'
edit(gl,pref,pref+'''
    m_stationFast = CAppConfig::GetInstance().GetPreferenceBoolean("station.fast");
    if(m_stationFast) m_fbScale = 0.5f;
    station::halfScale.store(m_stationFast ? 1U : 0U, std::memory_order_relaxed);
    m_stationPace = {};
    m_vertexCursor = m_vertexCapacity = 0;
    m_stationUboBound = false;''')
# Texture and GS memory addresses remain in PS2 pixels. Float conversion occurs
# only at the allocation, viewport, scissor, copy and host readback boundary.
edit(gl,'''glScissor(m_renderState.scissorX * m_fbScale, m_renderState.scissorY * m_fbScale,
\t\t          m_renderState.scissorWidth * m_fbScale, m_renderState.scissorHeight * m_fbScale);''',
'''if(m_stationFast) {
            glScissor(m_renderState.scissorX / 2, m_renderState.scissorY / 2,
                station::extent(m_renderState.scissorX, m_renderState.scissorWidth),
                station::extent(m_renderState.scissorY, m_renderState.scissorHeight));
        } else {
            glScissor(m_renderState.scissorX * m_fbScale, m_renderState.scissorY * m_fbScale,
                m_renderState.scissorWidth * m_fbScale, m_renderState.scissorHeight * m_fbScale);
        }''')
edit(gl,'auto imgbuffer = Framework::CBitmap(trxReg.nRRW * m_fbScale, trxReg.nRRH * m_fbScale, 32);',
'''if(!trxReg.nRRW || !trxReg.nRRH) return;
        const auto width = m_stationFast ? station::extent(trxPos.nSSAX, trxReg.nRRW) : int(trxReg.nRRW * m_fbScale);
        const auto height = m_stationFast ? station::extent(trxPos.nSSAY, trxReg.nRRH) : int(trxReg.nRRH * m_fbScale);
        auto imgbuffer = Framework::CBitmap(width, height, 32);''')
edit(gl,'trxReg.nRRW * m_fbScale, trxReg.nRRH * m_fbScale, GL_RGBA','width, height, GL_RGBA')
# PS2 self-test reads a fixed 32x32 square from the origin.
edit(gl,'glReadPixels(trxPos.nSSAX, trxPos.nSSAY, trxReg.nRRW, trxReg.nRRH, GL_RGBA, GL_UNSIGNED_BYTE, pixels);',
'''if(m_stationFast) {
        uint32 small[16 * 16] = {};
        glReadPixels(0, 0, 16, 16, GL_RGBA, GL_UNSIGNED_BYTE, small);
        for(int y=0; y<32; ++y) for(int x=0; x<32; ++x) pixels[y*32+x]=small[(y/2)*16+x/2];
    } else glReadPixels(trxPos.nSSAX, trxPos.nSSAY, trxReg.nRRW, trxReg.nRRH, GL_RGBA, GL_UNSIGNED_BYTE, pixels);''')
# Omit only expensive drawing kicks after two slow fields. Complete command
# accounting and keep input, texture uploads and all game simulation alive.
edit(gl,'if(!m_drawEnabled) nDrawingKick = false;', '''if(!m_drawEnabled) nDrawingKick = false;
    if(m_stationFast && nDrawingKick && m_nVtxCount == 1) nDrawingKick = m_stationPace.draw(true);''')
edit(gl,'CGSHandler::MarkNewFrame();', '''if(m_stationFast) {
        using namespace std::chrono;
        const auto ms = duration_cast<milliseconds>(steady_clock::now().time_since_epoch()).count();
        m_stationPace.end(ms, m_drawCallCount);
    }
    CGSHandler::MarkNewFrame();''')
edit(gl,'m_validGlState = 0;\n\n\tconst auto& dispLayer = dispInfo.layers[0];', '''m_validGlState = 0;
    if(m_stationFast && m_stationPace.omit) {
        m_stationPace.omit = false;
        station::omitted.fetch_add(1, std::memory_order_relaxed);
        CGSHandler::FlipImpl(dispInfo);
        return;
    }
    const auto& dispLayer = dispInfo.layers[0];''')
# Upload consecutive chunks into unused portions of one streaming allocation.
# Orphan storage before reuse. Base-vertex offsets are in vertices, not bytes.
edit(gl,'''glBindBufferBase(GL_UNIFORM_BUFFER, 0, m_vertexParamsBuffer);
\tglBindBufferBase(GL_UNIFORM_BUFFER, 1, m_fragmentParamsBuffer);''',
'''if(!m_stationFast || !m_stationUboBound) {
        glBindBufferBase(GL_UNIFORM_BUFFER, 0, m_vertexParamsBuffer);
        glBindBufferBase(GL_UNIFORM_BUFFER, 1, m_fragmentParamsBuffer);
        m_stationUboBound = true;
    }''')
edit(gl,'glBufferData(GL_ARRAY_BUFFER, sizeof(PRIM_VERTEX) * m_vertexBuffer.size(), m_vertexBuffer.data(), GL_STREAM_DRAW);',
'''GLint firstVertex = 0;
    if(m_stationFast && m_vertexBuffer.size() <= 32768) {
        const unsigned n = static_cast<unsigned>(m_vertexBuffer.size());
        if(m_vertexCursor + n > m_vertexCapacity) {
            m_vertexCapacity = 32768;
            m_vertexCursor = 0;
            glBufferData(GL_ARRAY_BUFFER, sizeof(PRIM_VERTEX) * m_vertexCapacity, nullptr, GL_STREAM_DRAW);
        }
        firstVertex = m_vertexCursor;
        glBufferSubData(GL_ARRAY_BUFFER, sizeof(PRIM_VERTEX) * m_vertexCursor, sizeof(PRIM_VERTEX) * n, m_vertexBuffer.data());
        m_vertexCursor += n;
    } else {
        m_vertexCursor = m_vertexCapacity = 0;
        glBufferData(GL_ARRAY_BUFFER, sizeof(PRIM_VERTEX) * m_vertexBuffer.size(), m_vertexBuffer.data(), GL_STREAM_DRAW);
    }''')
edit(gl,'glDrawArrays(primitiveMode, 0, m_vertexBuffer.size());','glDrawArrays(primitiveMode, firstVertex, m_vertexBuffer.size());')
