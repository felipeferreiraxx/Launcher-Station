#!/bin/bash
set -eu
cd "$(dirname "$0")"
docker run --rm --network none -v "$PWD:/src" -w /src pspdev/pspdev@sha256:197b0f4e483ad9d1a24cf43a1656d2bd19ab372666421d181c37d2b5fbb0b945 sh -c 'make && mksfoex -s DISC_ID=STAN00308 -s CATEGORY=UG "Station Sprint" PARAM.SFO'
mkdir -p disc/PSP_GAME/SYSDIR
cp sprint.prx disc/PSP_GAME/SYSDIR/EBOOT.BIN
cp PARAM.SFO disc/PSP_GAME/
printf 'STAN-00308|0000000000000000|0001|G' > disc/UMD_DATA.BIN
genisoimage -quiet -iso-level 3 -N -D -V STAN00308 -o "$RUNNER_TEMP/private.iso" disc
