#!/bin/bash
set -euo pipefail
abi=$1
dest="$PWD/pair308/$abi"
mkdir -p "$dest"
cd upstream
test "$(git rev-parse HEAD)" = fcca0c4ad8dc6cbc4f182194a067247a9c564f7c
git submodule update --init --recursive --depth 1 --jobs 6 || git submodule update --init --recursive --jobs 3
if ! command -v ninja >/dev/null;then sudo apt-get update -qq; sudo apt-get install -y ninja-build;fi
python3 - <<'PY'
from pathlib import Path
for ext in ('cpp','h'):
    p=Path('Source/PH_Generic.'+ext)
    s=p.read_text()
    if ext=='h':
        s='#include <atomic>\n'+s.replace('States[PS2::','States[2 * PS2::').replace('bool m_buttonStates','std::atomic<bool> m_buttonStates').replace('float m_axisStates','std::atomic<float> m_axisStates')
    else:
        s=s.replace('for(unsigned int i = 0;', 'for(unsigned int port = 0; port < 2; ++port)\n\t\tfor(unsigned int i = 0;')
        s=s.replace('States[i]', 'States[i + port * PS2::CControllerInfo::MAX_BUTTONS]').replace('State(0, button','State(port, button')
        s=s.replace('assert(buttonId < PS2::CControllerInfo::MAX_BUTTONS);','if(buttonId >= 2 * PS2::CControllerInfo::MAX_BUTTONS) return;')
        assert s.count('State(port, button')==2
        s=s.replace('memset(&m_buttonStates, 0, sizeof(m_buttonStates));','for(auto& x : m_buttonStates) x.store(false);').replace('memset(&m_axisStates, 0, sizeof(m_axisStates));','for(auto& x : m_axisStates) x.store(0.0f);')
        assert 'memset(' not in s
    p.write_text(s)
PY
python3 ../checks/play309.py
python3 ../checks/play314.py
ndk="$ANDROID_HOME/ndk/27.2.12479018"
if [ ! -d "$ndk" ];then "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'ndk;27.2.12479018';fi
export CMAKE_POLICY_VERSION_MINIMUM=3.5
cmake -S . -B out -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release -DANDROID_CPP_FEATURES="exceptions rtti" -DCMAKE_CXX_FLAGS="-frtti"
cmake --build out --target Play --parallel 4
"$ndk"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip -o "$dest/libPlay.so" "$(find out -name libPlay.so | head -1)"
sha256sum "$dest/libPlay.so"
