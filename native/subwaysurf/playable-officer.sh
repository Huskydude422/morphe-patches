#!/bin/sh
# Assembles playable-officer.s for Subway Surfers 3.42.2 and prints the cave as hex (the NativeSite replacement
# for "code cave" in PlayableOfficerPatch.kt). It calls guard_key in the stage selector's cave, so that one is
# assembled first. Needs llvm-mc, ld.lld and llvm-objcopy.
set -e
cd "$(dirname "$0")"
sh ./stage-selector.sh > /dev/null
GUARD_KEY=0x$(llvm-nm /tmp/stage-selector.elf | awk '$3=="guard_key"{print $1}')
llvm-mc -triple=aarch64-linux-gnu -filetype=obj playable-officer.s -o /tmp/playable-officer.o
ld.lld -m aarch64linux -Ttext=0x1cbc204 -e _start --defsym=GUARD_KEY=$GUARD_KEY \
  --defsym=FL_OFF=0x400a8e7 --defsym=GOT_N=0x3d216c8 --defsym=GOT_TS=0x3d17320 --defsym=GOT_GA=0x3d18600 \
  --defsym=GOT_INST=0x3d17df0 --defsym=INIT=0x1973ac0 --defsym=CLASSINIT=0x1973bc4 --defsym=STREQ=0x2ee97c0 \
  --defsym=GETASSET=0x2299934 --defsym=TFIND=0x38b3d94 --defsym=OBJ_ALIVE=0x38aabc4 --defsym=GET_TRANSFORM=0x38a3d90 \
  --defsym=GET_GO=0x38a3dcc --defsym=DESTROY=0x38ab870 --defsym=SETREN=0x1ee52a0 --defsym=INSTANTIATE=0x21d9bd8 \
  --defsym=SETNAME=0x38aade4 --defsym=SETVISUALS=0x1a6a114 --defsym=SET_LOCALPOS=0x38b01c8 \
  --defsym=RENDER_EN=0x3877554 --defsym=SETACTIVE=0x38a6dd4 --defsym=SHADOW_VIS=0x1ef2dec \
  --defsym=ASSIGN=0x1ee79c8 --defsym=RELOAD_CONT=0x1ee7890 --defsym=GET_PARENT=0x38b0e70 --defsym=GETTYPE=0x30cab70 \
  --defsym=GETCOMPINCHILDREN=0x38a4014 --defsym=A_SETTRIGGER=0x38549d8 --defsym=A_SETTRIGGER_C=0x38549dc \
  --defsym=A_RESETTRIGGER=0x3854ae8 --defsym=A_RESETTRIGGER_C=0x3854aec --defsym=A_SETBOOL=0x3854658 \
  --defsym=A_SETBOOL_C=0x385465c --defsym=A_SETINT=0x38548b8 --defsym=A_SETINT_C=0x38548bc \
  --defsym=A_SETFLOAT=0x3854320 --defsym=A_SETFLOAT_C=0x3854324 \
  /tmp/playable-officer.o -o /tmp/playable-officer.elf
llvm-objcopy -O binary --only-section=.text /tmp/playable-officer.elf /tmp/playable-officer.bin
llvm-nm /tmp/playable-officer.elf | grep " t " | sort
od -An -v -tx1 /tmp/playable-officer.bin | tr -d ' \n'; echo
