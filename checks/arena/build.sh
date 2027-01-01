#!/bin/bash
set -eu
cd "$(dirname "$0")"
docker run --rm --network none -v "$PWD:/src" -w /src pspdev/pspdev:latest sh -c 'make && mksfoex -s DISC_ID=STAN00308 -s CATEGORY=UG "Station Sprint" PARAM.SFO'
mkdir -p disc/PSP_GAME/SYSDIR
cp sprint.prx disc/PSP_GAME/SYSDIR/EBOOT.BIN
cp PARAM.SFO disc/PSP_GAME/
printf 'STAN-00308|0000000000000000|0001|G' > disc/UMD_DATA.BIN
genisoimage -quiet -iso-level 3 -N -D -V STAN00308 -o "$RUNNER_TEMP/private.iso" disc
