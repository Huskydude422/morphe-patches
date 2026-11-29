// Subway Surfers 3.42.2 stage selector: code cave for "Subway Surfers Stage Selector"
// (patches/src/main/kotlin/app/subwaysurf/patches/backport/StageSelectorPatch.kt).
//
// Placed over TestingMetricsBuilder.MeasureRendering (0x1cbcb44, 2588 bytes, only called by SYBO's test lab).
// Build with ./stage-selector.sh (llvm-mc + ld.lld); the symbols are the game's own methods and GOT slots.
//
//   FLAG       0x400a8e8  MeasureRendering's "method initialized" byte, free now: 1 = the boombox list shows stages, 2 = stages, opened during a run, 3 = guards
//   GOT_A      0x3d216c8  string literal "ui_change_top_run_country_view", used as the PlayerPrefs key
//   GOT_GD     0x3d18b18  method slot of Lazy<GeneralData>.get_Value (SettingsSlice._generalData)
//   GOT_SL     0x3d18790  SceneLoadingDefault class: static field 0 is a Lazy<CitiesManager>; GOT_CMGET 0x3d185d8
//                         the method slot of its get_Value; GOT_CRGET 0x3d17a50 Lazy<CoreRunnerManager>.get_Value
//   INIT       0x1973ac0  il2cpp_codegen_initialize_runtime_metadata; CLASSINIT 0x1973bc4 il2cpp_runtime_class_init
//   GETSTR     0x38a145c  PlayerPrefs.GetString(key); SETSTR 0x38a1388 SetString; PPSAVE 0x38a1504 Save
//   SUBSTR     0x2ef9738  String.Substring(int)
//   TRAVEL     0x1cb8448  TestLabAbstractScenario.TravelToCity(CityEntry): LoadCityAsync + GenerateRoute
//   CM_GETCITY 0x1d29700  CitiesManager.GetCity(id); FEATURED 0x1d29514 CitiesManager.GetFeaturedOrBuiltInCity
//   ISREL      0x1b9f63c  ChangeMusicSlice.IsRelatedToSearch; REFRESH 0x1b9f330 ChangeMusicSlice.RefreshList
//   GDGET      0x2a09448  Lazy<T>.get_Value; MUSICNAME 0x1e4e5d8 GeneralData.GetMusicName
//   COUNTRYKEY 0x1aa9494  LocalizationKeyComposer.GetCountryNameKey
//   GOT_B      0x3d216d0  string literal "ui_change_music_view", the PlayerPrefs key of the picked guard
//   GOT_TS     0x3d17320  ThemeSystem class (static instance; +0x38 its current ThemeLoading, whose +0x20 is the
//                         loader group and +0x28 the stage's config key)
//   REGISTER   0x2299b60  AbstractAssetLoaderGroup.Register<ThemeConfig> (method slot in x2 from the caller)
//   REGFB      0x2299c48  RegisterFallback<ThemeConfig>, method slot GOT_FB 0x3d185c8
//   GETASSET   0x2299934  GetAsset<ThemeConfig>, method slot GOT_GA 0x3d18600
//   CITYKEY    0x1e4cf94  CityEntry.GetAddressablesKey; LOADEDCITY 0x1d294ec CitiesManager.GetLoadedCity
//   STREQ      0x2ee97c0  String.op_Equality; TB_CONT 0x1b71550 (FreeTokenBoxPromotionMenuButton)
//   JB_CONT / CN_CONT / SEL_CONT: the second instruction of HandleOnClickJukebox / HandleOnClickCountry /
//                         HandleOnSelectMusic, where the entry hooks continue after redoing the first one.
// Stage selector code cave for Subway Surfers 3.42.2 (placed over TestingMetricsBuilder.MeasureRendering)
    .text
    .globl _start
_start:
    ret                                   // MeasureRendering itself (test-lab only) now does nothing

// x0 = pref key string (ui literal reused as the PlayerPrefs key)
get_key:
    stp x29, x30, [sp, #-16]!
    adrp x0, GOT_A
    ldr x0, [x0, :lo12:GOT_A]
    bl INIT
    adrp x8, GOT_A
    ldr x8, [x8, :lo12:GOT_A]
    ldr x0, [x8]
    ldp x29, x30, [sp], #16
    ret

// w0 = 1 if string x0 starts with "stage:", 2 for "guard:", else 0 (clobbers x9-x14 only)
is_kind:
    cbz x0, 1f
    ldr w12, [x0, #0x10]
    cmp w12, #6
    b.lt 1f
    ldur x13, [x0, #0x14]
    ldur w12, [x0, #0x1c]
    movz w14, #0x0065                     // "e:"
    movk w14, #0x003a, lsl #16
    cmp w12, w14
    b.ne 2f
    movz x14, #0x0073                     // "stag"
    movk x14, #0x0074, lsl #16
    movk x14, #0x0061, lsl #32
    movk x14, #0x0067, lsl #48
    cmp x13, x14
    b.ne 1f
    mov w0, #1
    ret
2:  movz w14, #0x0064                     // "d:"
    movk w14, #0x003a, lsl #16
    cmp w12, w14
    b.ne 1f
    movz x14, #0x0067                     // "guar"
    movk x14, #0x0075, lsl #16
    movk x14, #0x0061, lsl #32
    movk x14, #0x0072, lsl #48
    cmp x13, x14
    b.ne 1f
    mov w0, #2
    ret
1:  mov w0, #0
    ret

// x0 = PlayerPrefs.GetString(the literal whose GOT entry is at x0)
get_pref:
    stp x29, x30, [sp, #-0x20]!
    str x19, [sp, #0x10]
    mov x19, x0
    ldr x0, [x19]
    bl INIT
    ldr x8, [x19]
    ldr x0, [x8]
    mov x1, xzr
    bl GETSTR
    ldr x19, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// x0 = saved guard key ("guard:<id>"), or null
saved_guard:
    stp x29, x30, [sp, #-16]!
    adrp x0, GOT_B
    add x0, x0, :lo12:GOT_B
    bl get_pref
    mov x8, x0
    bl is_kind
    cmp w0, #2
    csel x0, x8, xzr, eq
    ldp x29, x30, [sp], #16
    ret

// x0 = the saved guard's theme addressables key ("<city>_config"), or null
guard_key:
    stp x29, x30, [sp, #-0x20]!
    str x19, [sp, #0x10]
    bl saved_guard
    cbz x0, 9f
    mov w1, #6
    mov x2, xzr
    bl SUBSTR
    mov x19, x0
    bl get_cities
    cbz x0, 9f
    mov x1, x19
    mov x2, xzr
    bl CM_GETCITY
    cbz x0, 9f
    mov x1, xzr
    bl CITYKEY
9:  ldr x19, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// x0 = saved stage key, or null when none is saved
saved_stage:
    stp x29, x30, [sp, #-16]!
    bl get_key
    mov x1, xzr
    bl GETSTR
    mov x8, x0
    bl is_kind
    cmp w0, #1
    csel x0, x8, xzr, eq
    ldp x29, x30, [sp], #16
    ret

// SettingsSlice.HandleOnClickJukebox entry: boombox list shows music
jb_entry:
    adrp x9, FLAG
    strb wzr, [x9, :lo12:FLAG]
    str x30, [sp, #-0x20]!
    b JB_CONT

// SettingsSlice.HandleOnClickCountry entry: same list, stage mode (2 = opened during a run: pick only, load later)
cn_entry:
    stp x29, x30, [sp, #-0x20]!
    str x19, [sp, #0x10]
    mov x19, x0
    adrp x0, GOT_CRGET
    ldr x0, [x0, :lo12:GOT_CRGET]
    bl INIT
    mov w10, #1
    ldr x0, [x19, #0x218]                 // SettingsSlice._coreRunnerManager (Lazy<CoreRunnerManager>)
    cbz x0, 1f
    adrp x8, GOT_CRGET
    ldr x8, [x8, :lo12:GOT_CRGET]
    ldr x1, [x8]
    bl GDGET                              // Lazy.get_Value
    mov w10, #1
    cbz x0, 1f
    ldrb w8, [x0, #0x10]                  // IsInActiveRun
    cbz w8, 1f
    mov w10, #2
1:  adrp x9, FLAG
    strb w10, [x9, :lo12:FLAG]
    mov x0, x19
    ldr x19, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    str x30, [sp, #-0x20]!
    b CN_CONT

// FreeTokenBoxPromotionMenuButton.HandleClickActionButton entry (main menu): same list, guard mode
tb_entry:
    adrp x9, FLAG
    mov w10, #3
    strb w10, [x9, :lo12:FLAG]
    str x30, [sp, #-0x20]!
    b TB_CONT

// ChangeMusicSlice.OnPrepare: x8 = the entry to highlight (x0 = settings model)
prep_hook:
    adrp x9, FLAG
    ldrb w9, [x9, :lo12:FLAG]
    cbnz w9, 1f
    ldr x8, [x0, #0x48]
    ret
1:  stp x29, x30, [sp, #-16]!
    cmp w9, #3
    b.eq 2f
    bl saved_stage
    b 3f
2:  bl saved_guard
3:  mov x8, x0
    ldp x29, x30, [sp], #16
    ret

// ChangeMusicSlice.RefreshList, instead of IsRelatedToSearch(this, name): x23 = MusicEntry
filter_hook:
    stp x29, x30, [sp, #-16]!
    bl ISREL
    cbz w0, 2f
    ldr x0, [x23, #0x10]
    bl is_kind
    adrp x9, FLAG
    ldrb w9, [x9, :lo12:FLAG]
    cmp w9, #0
    cset w10, ne                          // 0 music, 1 stages, 2 guards
    cmp w9, #3
    cinc w10, w10, eq
    cmp w0, w10
    cset w0, eq
2:  ldp x29, x30, [sp], #16
    ret

// x0 = CitiesManager (SceneLoadingDefault's static Lazy<CitiesManager>), or null
get_cities:
    stp x29, x30, [sp, #-16]!
    adrp x0, GOT_SL
    ldr x0, [x0, :lo12:GOT_SL]
    bl INIT
    adrp x0, GOT_CMGET
    ldr x0, [x0, :lo12:GOT_CMGET]
    bl INIT
    adrp x8, GOT_SL
    ldr x8, [x8, :lo12:GOT_SL]
    ldr x0, [x8]
    ldr w9, [x0, #0xe0]
    cbnz w9, 1f
    bl CLASSINIT
    adrp x8, GOT_SL
    ldr x8, [x8, :lo12:GOT_SL]
    ldr x0, [x8]
1:  ldr x8, [x0, #0xb8]
    ldr x0, [x8]
    cbz x0, 2f
    adrp x8, GOT_CMGET
    ldr x8, [x8, :lo12:GOT_CMGET]
    ldr x1, [x8]
    bl GDGET
2:  ldp x29, x30, [sp], #16
    ret

// ChangeMusicSlice.HandleOnSelectMusic(this, key)
sel_entry:
    adrp x9, FLAG
    ldrb w9, [x9, :lo12:FLAG]
    cbnz w9, 1f
    stp x30, x21, [sp, #-0x20]!
    b SEL_CONT
1:  stp x29, x30, [sp, #-0x30]!
    stp x19, x20, [sp, #0x10]
    stp x21, x22, [sp, #0x20]
    mov x19, x0
    mov x20, x1
    mov x0, x1
    bl is_kind
    adrp x9, FLAG
    ldrb w9, [x9, :lo12:FLAG]
    cmp w9, #3
    b.eq 5f
    cmp w0, #1
    b.ne 9f
    mov x0, x20
    mov w1, #6
    mov x2, xzr
    bl SUBSTR
    mov x21, x0
    bl get_cities
    cbz x0, 9f
    mov x1, x21
    mov x2, xzr
    bl CM_GETCITY
    cbz x0, 9f
    mov x22, x0
    str x20, [x19, #0x118]
    bl get_key
    mov x1, x20
    mov x2, xzr
    bl SETSTR
    mov x0, xzr
    bl PPSAVE
    adrp x9, FLAG                         // picked during a run: the stage loads on the next start
    ldrb w9, [x9, :lo12:FLAG]
    cmp w9, #1
    b.ne 3f
    mov x0, xzr
    mov x1, x22
    mov x2, xzr
    bl TRAVEL
3:  mov x0, x19
    bl REFRESH
    b 9f
5:  cmp w0, #2                            // guard: save it and reload the current stage so it shows
    b.ne 9f
    str x20, [x19, #0x118]
    adrp x0, GOT_B
    ldr x0, [x0, :lo12:GOT_B]
    bl INIT
    adrp x8, GOT_B
    ldr x8, [x8, :lo12:GOT_B]
    ldr x0, [x8]
    mov x1, x20
    mov x2, xzr
    bl SETSTR
    mov x0, xzr
    bl PPSAVE
    bl get_cities
    cbz x0, 6f
    mov x1, xzr
    bl LOADEDCITY
    cbz x0, 6f
    mov x1, x0
    mov x0, xzr
    mov x2, xzr
    bl TRAVEL
6:  mov x0, x19
    bl REFRESH
9:  ldp x21, x22, [sp, #0x20]
    ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x30
    ret

// SceneLoadingDefault.Load, instead of CitiesManager.GetFeaturedOrBuiltInCity(x0): the saved stage wins
boot_pick:
    stp x29, x30, [sp, #-0x20]!
    stp x19, x20, [sp, #0x10]
    mov x19, x0
    bl saved_stage
    cbz x0, 8f
    mov w1, #6
    mov x2, xzr
    bl SUBSTR
    mov x1, x0
    mov x0, x19
    mov x2, xzr
    bl CM_GETCITY
    cbz x0, 8f
    str x0, [x19, #0x10]
    b 9f
8:  mov x0, x19
    mov x1, xzr
    bl FEATURED
9:  ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// MainRunnerSceneContext.GetThemeInfoToLoad, instead of "ldr x20, [x22, #0x10]" (the scene's TargetCity):
// the saved stage wins, also for a scene info made before the stage was picked
info_hook:
    stp x29, x30, [sp, #-0x20]!
    stp x19, x21, [sp, #0x10]
    ldr x20, [x22, #0x10]
    bl saved_stage
    cbz x0, 9f
    mov w1, #6
    mov x2, xzr
    bl SUBSTR
    mov x19, x0
    bl get_cities
    cbz x0, 9f
    mov x1, x19
    mov x2, xzr
    bl CM_GETCITY
    cbz x0, 9f
    mov x20, x0
9:  ldp x19, x21, [sp, #0x10]
    ldp x29, x30, [sp], #0x20
    ret

// ThemeLoading..ctor, instead of its tail call Register<ThemeConfig>(group, key): also load the saved guard's
// theme config in the same group, falling back to this stage's config if it can't load
reg_hook:
    stp x29, x30, [sp, #-0x30]!
    stp x19, x20, [sp, #0x10]
    stp x21, x22, [sp, #0x20]
    mov x19, x0
    mov x20, x1
    mov x21, x2
    bl REGISTER
    bl guard_key
    cbz x0, 9f
    mov x22, x0
    mov x1, x20
    mov x2, xzr
    bl STREQ
    cbnz w0, 9f
    mov x0, x19
    mov x1, x22
    mov x2, x21
    bl REGISTER
    adrp x0, GOT_FB
    ldr x0, [x0, :lo12:GOT_FB]
    bl INIT
    adrp x8, GOT_FB
    ldr x8, [x8, :lo12:GOT_FB]
    ldr x3, [x8]
    mov x0, x19
    mov x1, x22
    mov x2, x20
    bl REGFB
9:  ldp x21, x22, [sp, #0x20]
    ldp x19, x20, [sp, #0x10]
    ldp x29, x30, [sp], #0x30
    ret

// ChaserBehaviour.PrepareChasers(this, ThemeConfig x20), instead of "ldr x0, [x22]": use the saved guard's theme
// config for the chaser graphics when the current theme loading has it
guard_cfg:
    stp x29, x30, [sp, #-0x30]!
    stp x19, x21, [sp, #0x10]
    stp x23, x24, [sp, #0x20]
    bl guard_key
    cbz x0, 9f
    mov x23, x0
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
    ldr x0, [x8]                          // ThemeSystem
    cbz x0, 9f
    ldr x21, [x0, #0x38]                  // its ThemeLoading
    cbz x21, 9f
    ldr x24, [x21, #0x20]                 // the loader group
    cbz x24, 9f
    ldr x1, [x21, #0x28]                  // this stage's key: nothing to swap
    mov x0, x23
    mov x2, xzr
    bl STREQ
    cbnz w0, 9f
    adrp x0, GOT_GA
    ldr x0, [x0, :lo12:GOT_GA]
    bl INIT
    adrp x8, GOT_GA
    ldr x8, [x8, :lo12:GOT_GA]
    ldr x2, [x8]
    mov x0, x24
    mov x1, x23
    bl GETASSET
    cbz x0, 9f
    ldr x8, [x0, #0x30]                   // ChaserGraphicsPrefab
    cbz x8, 9f
    mov x20, x0
9:  ldp x23, x24, [sp, #0x20]
    ldp x19, x21, [sp, #0x10]
    ldp x29, x30, [sp], #0x30
    ldr x0, [x22]
    ret

// SettingsSlice.OnPrepare, instead of GetCountryNameKey(composer, country): x19 = SettingsSlice
ctext_hook:
    stp x29, x30, [sp, #-0x30]!
    stp x21, x22, [sp, #0x10]
    stp x23, x24, [sp, #0x20]
    mov x21, x0
    mov x22, x1
    bl saved_stage
    cbz x0, 8f
    mov x23, x0
    adrp x0, GOT_GD
    ldr x0, [x0, :lo12:GOT_GD]
    bl INIT
    ldr x0, [x19, #0x240]
    cbz x0, 8f
    adrp x8, GOT_GD
    ldr x8, [x8, :lo12:GOT_GD]
    ldr x1, [x8]
    bl GDGET
    cbz x0, 8f
    mov x1, x23
    mov x2, xzr
    bl MUSICNAME
    cbnz x0, 9f
8:  mov x0, x21
    mov x1, x22
    mov x2, xzr
    bl COUNTRYKEY
9:  ldp x23, x24, [sp, #0x20]
    ldp x21, x22, [sp, #0x10]
    ldp x29, x30, [sp], #0x30
    ret
