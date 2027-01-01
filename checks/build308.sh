#!/bin/bash
# PPSSPP 1.19.3, GPL-2.0-or-later. Station change: local pair on Android.
set -eu
abi=$1
dest="$PWD/local308/$abi"
mkdir -p "$dest"
cd upstream
git submodule update --init --recursive --depth 1 --jobs 8 -- ffmpeg ext
if ! command -v ninja >/dev/null;then sudo apt-get update -qq; sudo apt-get install -y ninja-build;fi
python3 - <<'PY'
from pathlib import Path
def edit(file,old,new):
    p=Path('Core/HLE/'+file+'.cpp')
    s=p.read_text()
    assert s.count(old)==1
    p.write_text('#include <cstdlib>\n'+s.replace(old,new))
edit('sceNet','uint32_t localIP = 0x7F000001 + PPSSPP_ID - 1;', '''uint32_t localIP = std::getenv("STATION_SECOND_PSP") ? 0x7F000002 : (0x7F000001 + PPSSPP_ID - 1);''')
edit('proAdhocServer','local.sin_addr.s_addr = INADDR_ANY;', 'local.sin_addr.s_addr = htonl(INADDR_LOOPBACK);')
PY
ndk="$ANDROID_HOME/ndk/27.2.12479018"
if [ ! -d "$ndk" ];then "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'ndk;27.2.12479018';fi
export CMAKE_POLICY_VERSION_MINIMUM=3.5
# Hide private FFmpeg archive symbols in the shared JNI library.
echo 'target_link_options(ppsspp_jni PRIVATE "-Wl,-Bsymbolic" "-Wl,--exclude-libs,ALL")' >> CMakeLists.txt
cmake -S . -B out -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release -DCMAKE_CXX_FLAGS_RELEASE="-O2 -g0 -DNDEBUG" -DCMAKE_C_FLAGS_RELEASE="-O2 -g0 -DNDEBUG"
cmake --build out --target ppsspp_jni --parallel 4
"$ndk"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip -o "$dest/libppsspp_jni.so" "$(find out -name libppsspp_jni.so | head -1)"
sha256sum "$dest/libppsspp_jni.so"
