#!/bin/bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
play=$(cd "$1" && pwd)
test "$(git -C "$play" rev-parse HEAD)" = 8de4a71f5215ef38e357ac77a07948eb3424448f
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cd "$out"
mkdir Source
cp "$play"/Source/PH_Generic.{cpp,h} Source
sed -n '/^python3 - /,/^PY$/p' "$root/checks/play308.sh" | bash
g++ -std=c++17 -O1 -fsanitize=address,undefined -I Source -I "$play/Source" -I "$play/deps/Framework/include" \
    "$root/checks/PlayPortsTest.cpp" Source/PH_Generic.cpp "$play"/Source/{ControllerInfo,PadHandler}.cpp -o ports
./ports
