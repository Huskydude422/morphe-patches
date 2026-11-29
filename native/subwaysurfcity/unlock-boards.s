// Unlock All Boards cave, placed over BoardService.InitializeDebugDatalessBoards (debug-only, call bypassed).
// BoardService.IsBoardUnlocked(this, id) branches here: when the board is not owned yet it is granted with
// BoardService.SetBoardUnlocked(this, id, true) and reported as owned.
    .text
    .globl board_hook
board_hook:
    stp x29, x30, [sp, #-32]!
    stp x19, x20, [sp, #16]
    mov x19, x0
    mov w20, w1
    bl orig
    tbnz w0, #0, 1f
    mov x0, x19
    mov w1, w20
    mov w2, #1
    mov x3, xzr
    bl SETUNLOCKED
    mov w0, #1
1:  ldp x19, x20, [sp, #16]
    ldp x29, x30, [sp], #32
    ret
orig:
    stp x30, x21, [sp, #-0x20]!
    b ISUNLOCKED_CONT
