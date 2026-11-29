// Playable officer: code cave for "Subway Surfers Playable Officer" (over TestingMetricsBuilder.MeasureMemory,
// 0x1cbc204, 2368 bytes, test-lab only). When the selected surfer is "officer", the stage's guard model (or the
// one picked with the guard picker) is put on the player in place of the stand-in surfer's model.
// Build with ./playable-officer.sh. Game symbols (3.42.2):
//   FL_OFF     0x400a8e7  MeasureMemory's "method initialized" byte, free now: 1 = the player's surfer is the officer
//   GOT_N      0x3d216c8  string literal used as the officer model's GameObject name
//   GOT_INST   0x3d17df0  method slot of Object.Instantiate<ChaserGraphics>(original, parent) (INSTANTIATE 0x21d9bd8)
//   SETVISUALS 0x1a6a114  ChaserGraphics.SetVisuals; SETREN 0x1ee52a0 CharacterGraphics.SetRenderersEnabled
//   ASSIGN     0x1ee79c8  CharacterGraphicsController.AssignCharacterOutfit; RELOAD_CONT 0x1ee7890 ReloadCharacter+4
//   A_SET*     Animator.Set{Trigger,Bool,Integer,Float}ID / ResetTriggerID; *_C = their second instruction
//   GUARD_KEY  guard_key in stage-selector.s; the others are Unity engine methods (Transform.Find, Object.Destroy...)
    .text
    .globl _start
_start:
    ret

// ReloadCharacter(this, CharacterOutfitIdentifier* id, ...) entry: remember whether the surfer is "officer"
reload_entry:
    ldr x9, [x1]
    mov w10, #0
    cbz x9, 1f
    ldr w12, [x9, #0x10]
    cmp w12, #7
    b.ne 1f
    ldur x13, [x9, #0x14]
    movz x14, #0x006f                     // "offi"
    movk x14, #0x0066, lsl #16
    movk x14, #0x0066, lsl #32
    movk x14, #0x0069, lsl #48
    cmp x13, x14
    b.ne 1f
    ldur w13, [x9, #0x1c]
    movz w14, #0x0063                     // "ce"
    movk w14, #0x0065, lsl #16
    cmp w13, w14
    b.ne 1f
    ldrh w13, [x9, #0x20]
    cmp w13, #0x72                        // "r"
    b.ne 1f
    mov w10, #1
1:  adrp x9, FL_OFF
    strb w10, [x9, :lo12:FL_OFF]
    str x30, [sp, #-0x30]!
    b RELOAD_CONT

// x0 = the officer model under transform x0, or null
find_officer:
    stp x29, x30, [sp, #-0x20]!
    str x19, [sp, #0x10]
    mov x19, x0
    adrp x0, GOT_N
    ldr x0, [x0, :lo12:GOT_N]
    bl INIT
    adrp x8, GOT_N
    ldr x8, [x8, :lo12:GOT_N]
    ldr x1, [x8]
    mov x0, x19
    mov x2, xzr
    bl TFIND
    mov x19, x0
    cbz x0, 1f
    mov x1, xzr
    bl OBJ_ALIVE
    cmp w0, #0
    csel x0, x19, xzr, ne
1:  ldr x19, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// x0 = the current ThemeLoading, or null
get_loading:
    stp x29, x30, [sp, #-16]!
    adrp x8, GOT_TS
    ldr x8, [x8, :lo12:GOT_TS]
    ldr x0, [x8]
    ldr w9, [x0, #0xe0]
    cbnz w9, 1f
    bl CLASSINIT
    adrp x8, GOT_TS
    ldr x8, [x8, :lo12:GOT_TS]
    ldr x0, [x8]
1:  ldr x8, [x0, #0xb8]
    ldr x0, [x8]
    cbz x0, 2f
    ldr x0, [x0, #0x38]
2:  ldp x29, x30, [sp], #16
    ret

// x0 = the theme config whose guard to use: the picked guard's when loaded, else x0
chosen_cfg:
    stp x29, x30, [sp, #-0x30]!
    stp x19, x20, [sp, #0x10]
    stp x21, x22, [sp, #0x20]
    mov x19, x0
    bl GUARD_KEY
    cbz x0, 9f
    mov x20, x0
    bl get_loading
    cbz x0, 9f
    mov x21, x0
    ldr x22, [x21, #0x20]
    cbz x22, 9f
    ldr x1, [x21, #0x28]
    mov x0, x20
    mov x2, xzr
    bl STREQ
    cbnz w0, 9f
    adrp x0, GOT_GA
    ldr x0, [x0, :lo12:GOT_GA]
    bl INIT
    adrp x8, GOT_GA
    ldr x8, [x8, :lo12:GOT_GA]
    ldr x2, [x8]
    mov x0, x22
    mov x1, x20
    bl GETASSET
    cbz x0, 9f
    ldr x8, [x0, #0x30]
    cbz x8, 9f
    mov x19, x0
9:  mov x0, x19
    ldp x21, x22, [sp, #0x20]
    ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x30
    ret

// officer_apply(CharacterGraphicsController x0, ThemeConfig x1 or null)
officer_apply:
    stp x29, x30, [sp, #-0x40]!
    stp x19, x20, [sp, #0x10]
    stp x21, x22, [sp, #0x20]
    stp x23, x24, [sp, #0x30]
    mov x19, x0
    mov x20, x1
    mov x23, #0
    ldr x21, [x19, #0x98]                 // _modelGraphics
    cbz x21, 9f
    mov x0, x21
    mov x1, xzr
    bl GET_TRANSFORM
    cbz x0, 9f
    mov x22, x0
    bl find_officer
    cbz x0, 1f
    mov x1, xzr
    bl GET_GO
    mov x1, xzr
    bl DESTROY
    mov x23, #1
1:  adrp x9, FL_OFF
    ldrb w9, [x9, :lo12:FL_OFF]
    cbnz w9, 2f
    cbz x23, 9f                           // not the officer: bring the surfer back if we hid it
    mov x0, x21
    mov w1, #1
    mov x2, xzr
    bl SETREN
    b 9f
2:  cbnz x20, 3f
    bl get_loading
    cbz x0, 9f
    ldr x20, [x0, #0x18]                  // ThemeLoading.Current: the stage's ThemeConfig
    cbz x20, 9f
3:  mov x0, x20
    bl chosen_cfg
    mov x20, x0
    ldr x24, [x20, #0x30]                 // ChaserGraphicsPrefab
    cbz x24, 9f
    adrp x0, GOT_INST
    ldr x0, [x0, :lo12:GOT_INST]
    bl INIT
    adrp x8, GOT_INST
    ldr x8, [x8, :lo12:GOT_INST]
    ldr x2, [x8]
    mov x0, x24
    mov x1, x22
    bl INSTANTIATE                        // Object.Instantiate<ChaserGraphics>(prefab, model transform)
    cbz x0, 9f
    mov x24, x0
    adrp x8, GOT_N
    ldr x8, [x8, :lo12:GOT_N]
    ldr x1, [x8]
    mov x2, xzr
    bl SETNAME
    mov x0, x24
    mov x1, x20
    bl SETVISUALS
    ldr x0, [x24, #0x70]                  // primary root: on the player, not behind
    cbz x0, 4f
    movi d0, #0
    movi d1, #0
    movi d2, #0
    mov x1, xzr
    bl SET_LOCALPOS
4:  ldr x0, [x24, #0x28]                  // primary renderer on
    cbz x0, 5f
    mov w1, #1
    mov x2, xzr
    bl RENDER_EN
5:  ldr x0, [x24, #0x48]                  // no dog
    cbz x0, 6f
    mov x1, xzr
    bl GET_GO
    mov w1, #0
    mov x2, xzr
    bl SETACTIVE
6:  ldr x0, [x24, #0x88]
    cbz x0, 7f
    mov w1, #0
    mov x2, xzr
    bl SHADOW_VIS
7:  mov x0, x21                           // hide the stand-in surfer
    mov w1, #0
    mov x2, xzr
    bl SETREN
9:  ldp x23, x24, [sp, #0x30]
    ldp x21, x22, [sp, #0x20]
    ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x40
    ret

// CharacterGraphicsController.OnAssetsLoaded, instead of AssignCharacterOutfit(this, cfg, index): x19 = this
assign_hook:
    stp x29, x30, [sp, #-16]!
    bl ASSIGN
    mov x0, x19
    mov x1, xzr
    bl officer_apply
    ldp x29, x30, [sp], #16
    ret

// CharacterGraphicsController.HandleThemeLoadSuccess, instead of "ldr x0, [x20, #0xc8]": x20 = this, x19 = config
theme_hook:
    stp x29, x30, [sp, #-16]!
    mov x0, x20
    mov x1, x19
    bl officer_apply
    ldp x29, x30, [sp], #16
    ldr x0, [x20, #0xc8]
    ret

// CharacterGraphics.SetRenderersEnabled(this, enabled), instead of "mov w19, w1": keep the stand-in hidden
ren_hook:
    stp x29, x30, [sp, #-0x20]!
    stp x0, x8, [sp, #0x10]
    mov w19, w1
    cbz w19, 9f
    adrp x9, FL_OFF
    ldrb w9, [x9, :lo12:FL_OFF]
    cbz w9, 9f
    mov x1, xzr
    bl GET_TRANSFORM
    cbz x0, 9f
    bl find_officer
    cbz x0, 9f
    mov w19, #0
9:  ldp x0, x8, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// x0 = the officer's Animator when Animator x0 belongs to the player's model that carries the officer, else null
officer_anim:
    stp x29, x30, [sp, #-0x20]!
    stp x19, x20, [sp, #0x10]
    mov x19, x0
    mov x1, xzr
    bl GET_TRANSFORM
    cbz x0, 8f
    mov x20, x0
    bl find_officer
    cbnz x0, 1f
    mov x0, x20
    mov x1, xzr
    bl GET_PARENT
    cbz x0, 8f
    bl find_officer
    cbz x0, 8f
1:  mov x20, x0
    mov x0, x19
    bl GETTYPE                            // typeof(Animator), from the player's own
    mov x1, x0
    mov x0, x20
    mov w2, #0
    mov x3, xzr
    bl GETCOMPINCHILDREN
    cmp x0, x19
    b.ne 9f
8:  mov x0, xzr
9:  ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// Animator.Set<X>ID(this, id, value) entries: when the player's animator gets a parameter, so does the officer's
.macro MIRROR name, target, cont, first
\name:
    adrp x9, FL_OFF
    ldrb w9, [x9, :lo12:FL_OFF]
    cbz w9, 2f
    stp x29, x30, [sp, #-0x40]!
    stp x0, x1, [sp, #0x10]
    stp x2, x3, [sp, #0x20]
    str d0, [sp, #0x30]
    bl officer_anim
    cbz x0, 1f
    ldr x1, [sp, #0x18]
    ldr x2, [sp, #0x20]
    ldr x3, [sp, #0x28]
    ldr d0, [sp, #0x30]
    bl \target
1:  ldp x0, x1, [sp, #0x10]
    ldp x2, x3, [sp, #0x20]
    ldr d0, [sp, #0x30]
    ldp x29, x30, [sp], #0x40
2:  \first
    b \cont
.endm

    MIRROR mirror_trigger, A_SETTRIGGER, A_SETTRIGGER_C, "stp x30, x21, [sp, #-0x20]!"
    MIRROR mirror_reset, A_RESETTRIGGER, A_RESETTRIGGER_C, "stp x30, x21, [sp, #-0x20]!"
    MIRROR mirror_bool, A_SETBOOL, A_SETBOOL_C, "str x30, [sp, #-0x30]!"
    MIRROR mirror_int, A_SETINT, A_SETINT_C, "str x30, [sp, #-0x30]!"
    MIRROR mirror_float, A_SETFLOAT, A_SETFLOAT_C, "str d8, [sp, #-0x30]!"
