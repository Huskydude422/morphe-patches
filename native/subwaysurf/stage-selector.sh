#!/bin/sh
# Assembles stage-selector.s for Subway Surfers 3.42.2 and prints the cave as hex (the NativeSite replacement
# for "code cave" in StageSelectorPatch.kt). Needs llvm-mc, ld.lld and llvm-objcopy.
set -e
cd "$(dirname "$0")"
llvm-mc -triple=aarch64-linux-gnu -filetype=obj stage-selector.s -o /tmp/stage-selector.o
ld.lld -m aarch64linux -Ttext=0x1cbcb44 -e _start \
  --defsym=FLAG=0x400a8e8 --defsym=GOT_A=0x3d216c8 --defsym=GOT_GD=0x3d18b18 \
  --defsym=GOT_SL=0x3d18790 --defsym=GOT_CMGET=0x3d185d8 --defsym=GOT_CRGET=0x3d17a50 --defsym=INIT=0x1973ac0 --defsym=CLASSINIT=0x1973bc4 \
  --defsym=GETSTR=0x38a145c --defsym=SETSTR=0x38a1388 --defsym=PPSAVE=0x38a1504 --defsym=SUBSTR=0x2ef9738 \
  --defsym=TRAVEL=0x1cb8448 --defsym=CM_GETCITY=0x1d29700 --defsym=FEATURED=0x1d29514 \
  --defsym=ISREL=0x1b9f63c --defsym=REFRESH=0x1b9f330 --defsym=GDGET=0x2a09448 --defsym=MUSICNAME=0x1e4e5d8 \
  --defsym=COUNTRYKEY=0x1aa9494 \
  --defsym=GOT_B=0x3d216d0 --defsym=GOT_TS=0x3d17320 --defsym=GOT_FB=0x3d185c8 --defsym=GOT_GA=0x3d18600 \
  --defsym=REGISTER=0x2299b60 --defsym=REGFB=0x2299c48 --defsym=GETASSET=0x2299934 --defsym=CITYKEY=0x1e4cf94 \
  --defsym=LOADEDCITY=0x1d294ec --defsym=STREQ=0x2ee97c0 --defsym=TB_CONT=0x1b71550 --defsym=JB_CONT=0x1ba5574 --defsym=CN_CONT=0x1ba54fc --defsym=SEL_CONT=0x1b9f730 \
  /tmp/stage-selector.o -o /tmp/stage-selector.elf
llvm-objcopy -O binary --only-section=.text /tmp/stage-selector.elf /tmp/stage-selector.bin
llvm-nm /tmp/stage-selector.elf | grep " t " | sort
od -An -v -tx1 /tmp/stage-selector.bin | tr -d ' \n'; echo
