"""Apply deterministic changes to a disposable Play! fcca0c4 checkout, after the two-port patch."""
from pathlib import Path

def edit(name, old, new):
    path = Path("Source") / name
    text = path.read_text()
    if text.count(old) != 1:
        raise ValueError(f"unexpected source: {name} {old!r}")
    path.write_text(text.replace(old, new))

# Keep vblank, SPU and IOP clocks in sync using Play!'s own ratio API.
# ResetVM also runs on LoadExecPS2, so applying the ratio only in bootDiskImage loses it.
pref = 'CAppConfig::GetInstance().RegisterPreferenceBoolean(PREF_PS2_LIMIT_FRAMERATE, true);'
edit("PS2VM.cpp", pref, pref + '\n\tCAppConfig::GetInstance().RegisterPreferenceInteger("station.ee", 0);')
edit("PS2VM.cpp", 'SetEeFrequencyScale(1, 1);', '''switch(CAppConfig::GetInstance().GetPreferenceInteger("station.ee"))
    {
    case 1: SetEeFrequencyScale(3, 4); break;
    case 2: SetEeFrequencyScale(3, 5); break;
    default: SetEeFrequencyScale(1, 1); break;
    }''')
edit("PS2VM.h", "void SetEeFrequencyScale(uint32, uint32);", """void SetEeFrequencyScale(uint32, uint32);
    uint32 StationEePercent() const { return 100 * m_eeFreqScaleNumerator / m_eeFreqScaleDenominator; }""")

# Keep the default renderer for other games. Allow the user to bypass both optional
# framebuffer-fetch paths, using Play!'s existing standard OpenGL blending instead.
edit("PS2VM.cpp", 'RegisterPreferenceInteger("station.ee", 0);',
      'RegisterPreferenceInteger("station.ee", 0);\n\tCAppConfig::GetInstance().RegisterPreferenceBoolean("station.glsafe", false);')
edit("gs/GSH_OpenGL/GSH_OpenGL.cpp", "void CGSH_OpenGL::CheckExtensions()\n{", """void CGSH_OpenGL::CheckExtensions()
{
    m_hasFramebufferFetchExtension = false;
    m_hasFramebufferFetchDepthExtension = false;
    if(CAppConfig::GetInstance().GetPreferenceBoolean("station.glsafe")) return;
""")
edit("gs/GSH_OpenGL/GSH_OpenGL.cpp", 'if(!strcmp(extensionName, "GL_EXT_shader_framebuffer_fetch"))',
      'if(!extensionName) continue;\n\t\tif(!strcmp(extensionName, "GL_EXT_shader_framebuffer_fetch"))')

# Single owner on the Java emulator executor. One reference per bound Android surface.
jni = "ui_android/NativeInterop.cpp"
edit(jni, "int g_currentGsHandlerId = -1;", """int g_currentGsHandlerId = -1;
static ANativeWindow* stationWindow = nullptr;""")
acquire = "auto nativeWindow = ANativeWindow_fromSurface(env, surface);"
edit(jni, acquire, acquire + """
    if(nativeWindow == nullptr) {
        if(!env->ExceptionCheck()) env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "Surface unavailable");
        return;
    }""")
old = "\t\t\twindowUpdateListener->SetWindow(nativeWindow);\n\t\t}\n\t}\n}"
edit(jni, old, old[:-1] + """
    if(stationWindow) ANativeWindow_release(stationWindow);
    stationWindow = nativeWindow;
}

extern "C" JNIEXPORT void JNICALL Java_com_virtualapplications_play_NativeInterop_endSession(JNIEnv*, jclass)
{
    if(!g_virtualMachine) return;
    g_virtualMachine->Pause();
    g_virtualMachine->DestroyGSHandler();
    g_virtualMachine->DestroySoundHandler();
    g_virtualMachine->CDROM0_Reset();
    g_currentGsHandlerId = -1;
    if(stationWindow) ANativeWindow_release(stationWindow);
    stationWindow = nullptr;
}

// Report only while paused, immediately following boot.
extern "C" JNIEXPORT jint JNICALL Java_com_virtualapplications_play_NativeInterop_eePercent(JNIEnv*, jclass)
{
    return g_virtualMachine ? g_virtualMachine->StationEePercent() : 0;
}""")
edit("ui_android/GSH_OpenGLAndroid.h", "void InitializeImpl() override;", "void InitializeImpl() override;\n\tvoid ReleaseImpl() override;")
edit("ui_android/GSH_OpenGLAndroid.cpp", "void CGSH_OpenGLAndroid::PresentBackbuffer()", """void CGSH_OpenGLAndroid::ReleaseImpl()
{
    CGSH_OpenGL::ReleaseImpl();
    if(m_display == EGL_NO_DISPLAY) return;
    eglMakeCurrent(m_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    if(m_surface != EGL_NO_SURFACE) eglDestroySurface(m_display, m_surface);
    if(m_context != EGL_NO_CONTEXT) eglDestroyContext(m_display, m_context);
    eglTerminate(m_display);
    m_surface = EGL_NO_SURFACE;
    m_context = EGL_NO_CONTEXT;
    m_display = EGL_NO_DISPLAY;
}

void CGSH_OpenGLAndroid::PresentBackbuffer()""")
