#!/bin/sh
# Builds the Subway Surfers City 2.2.1 Unlock All board cave (UnlockAllPatch.kt, "code cave" site).
set -e
cd "$(dirname "$0")"
llvm-mc -triple=aarch64-linux-gnu -filetype=obj unlock-boards.s -o /tmp/unlock-boards.o
ld.lld -m aarch64linux -Ttext=0x69484ec --defsym=SETUNLOCKED=0x69476a8 --defsym=ISUNLOCKED_CONT=0x694757c \
    /tmp/unlock-boards.o -o /tmp/unlock-boards.elf 2>/dev/null
llvm-objcopy -O binary --only-section=.text /tmp/unlock-boards.elf /tmp/unlock-boards.bin
od -An -tx1 -v /tmp/unlock-boards.bin | tr -d ' \n'; echo
