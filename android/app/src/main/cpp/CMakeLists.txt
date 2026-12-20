cmake_minimum_required(VERSION 3.22.1)
project(np2android LANGUAGES C CXX)

set(NP2_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../NP2kai-master")

# Compatibility override headers MUST come first so compat/sysmng.h and compat/scrnmng.h
# intercept sdl/sysmng.h and sdl/scrnmng.h while keeping NP2kai-master untouched.
include_directories(BEFORE
    "${CMAKE_CURRENT_SOURCE_DIR}/compat"
    "${CMAKE_CURRENT_SOURCE_DIR}"
)

include_directories(
    "${NP2_DIR}"
    "${NP2_DIR}/cbus"
    "${NP2_DIR}/common"
    "${NP2_DIR}/diskimage"
    "${NP2_DIR}/diskimage/cd"
    "${NP2_DIR}/diskimage/fd"
    "${NP2_DIR}/embed"
    "${NP2_DIR}/embed/menu"
    "${NP2_DIR}/embed/menubase"
    "${NP2_DIR}/fdd"
    "${NP2_DIR}/font"
    "${NP2_DIR}/generic"
    "${NP2_DIR}/io"
    "${NP2_DIR}/mem"
    "${NP2_DIR}/sound"
    "${NP2_DIR}/sound/vermouth"
    "${NP2_DIR}/sound/mamebsd"
    "${NP2_DIR}/trap"
    "${NP2_DIR}/vram"
    "${NP2_DIR}/wab"
    "${NP2_DIR}/sdl"
    "${NP2_DIR}/i386c"
    "${NP2_DIR}/i386c/ia32"
    "${NP2_DIR}/i386c/ia32/instructions"
    "${NP2_DIR}/i386c/ia32/instructions/fpu"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat"
    "${NP2_DIR}/i386c/ia32/instructions/mmx"
    "${NP2_DIR}/i386c/ia32/instructions/sse"
    "${NP2_DIR}/sdl/libretro"
    "${NP2_DIR}/sdl/libretro/libretro-common/include"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/array"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/audio"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/audio/conversion"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/compat"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/dynamic"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/encodings"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/features"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/file"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/formats"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/gfx"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/gfx/math"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/gfx/scaler"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/glsm"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/glsym"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/libchdr"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/lists"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/math"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/net"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/queues"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/rthreads"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/streams"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/string"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/utils"
    "${NP2_DIR}/sdl/libretro/libretro-common/include/vfs"
)

file(GLOB NP2_BIOS_C "${NP2_DIR}/bios/*.c")
file(GLOB NP2_CBUS_C "${NP2_DIR}/cbus/*.c")
file(GLOB NP2_CODECNV_C "${NP2_DIR}/codecnv/*.c")
file(GLOB NP2_COMMON_C "${NP2_DIR}/common/*.c")
file(GLOB NP2_DISKIMG_C "${NP2_DIR}/diskimage/*.c")
file(GLOB NP2_DISKIMG_FD_C "${NP2_DIR}/diskimage/fd/*.c")
file(GLOB NP2_EMBED_C "${NP2_DIR}/embed/*.c")
file(GLOB NP2_EMBED_MENU_C "${NP2_DIR}/embed/menu/*.c")
file(GLOB NP2_EMBED_MENUBASE_C "${NP2_DIR}/embed/menubase/*.c")
file(GLOB NP2_FDD_C "${NP2_DIR}/fdd/*.c")
file(GLOB NP2_FONT_C "${NP2_DIR}/font/*.c")
file(GLOB NP2_IO_C "${NP2_DIR}/io/*.c")
file(GLOB NP2_IO_PCI_C "${NP2_DIR}/io/pci/*.c")
file(GLOB NP2_LIO_C "${NP2_DIR}/lio/*.c")
file(GLOB NP2_MEM_C "${NP2_DIR}/mem/*.c")
file(GLOB NP2_SOUND_GETSND_C "${NP2_DIR}/sound/getsnd/*.c")
# sound/mame/*.c (GPL) excluded; sound/mamebsd (BSD 3-Clause) is used via USE_MAME_BSD
file(GLOB NP2_SOUND_VERMOUTH_C "${NP2_DIR}/sound/vermouth/*.c")
file(GLOB NP2_TRAP_C "${NP2_DIR}/trap/*.c")
file(GLOB NP2_VRAM_C "${NP2_DIR}/vram/*.c")
file(GLOB NP2_WAB_C "${NP2_DIR}/wab/*.c")

file(GLOB NP2_I386C_C "${NP2_DIR}/i386c/*.c")
file(GLOB NP2_IA32_C "${NP2_DIR}/i386c/ia32/*.c")
file(GLOB NP2_IA32_INST_C "${NP2_DIR}/i386c/ia32/instructions/*.c")
file(GLOB NP2_SOFTFLOAT_C "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat/*.c")
file(GLOB NP2_SOFTFLOAT3_C "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat3/*.c")
file(GLOB NP2_MMX_C "${NP2_DIR}/i386c/ia32/instructions/mmx/*.c")
file(GLOB NP2_SSE_C "${NP2_DIR}/i386c/ia32/instructions/sse/*.c")
file(GLOB NP2_SSE2_C "${NP2_DIR}/i386c/ia32/instructions/sse2/*.c")
file(GLOB NP2_SSE3_C "${NP2_DIR}/i386c/ia32/instructions/sse3/*.c")
file(GLOB NP2_SSSE3_C "${NP2_DIR}/i386c/ia32/instructions/ssse3/*.c")
file(GLOB NP2_SSE4_C "${NP2_DIR}/i386c/ia32/instructions/sse4/*.c")
file(GLOB NP2_SSE4A_C "${NP2_DIR}/i386c/ia32/instructions/sse4a/*.c")

# sound/fmgen (FMGen) excluded; pure BSD-3-Clause OPNGEN/PSG/Rhythm/ADPCM and sound/mamebsd (ymfm BSD) only
file(GLOB NP2_MAMEBSD_CXX "${NP2_DIR}/sound/mamebsd/*.cpp")

# Work around upstream NP2kai issues at configure time without modifying NP2kai-master.
# Helper to normalize CRLF -> LF in memory for reliable exact matching across platforms.
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/pccore.c")
file(READ "${NP2_DIR}/pccore.c" _NP2_PCCORE_SRC)
string(REPLACE "\r\n" "\n" _NP2_PCCORE_SRC "${_NP2_PCCORE_SRC}")
string(REGEX REPLACE
    "(#else[ \t]+/\\* SUPPORT_FMGEN \\*/\n[ \t]*3,[ \t]*\\{0x0c, 0x0c, 0x08, 0x06, 0x03, 0x0c\\},[ \t]*100,[ \t]*64,[ \t]*64,[ \t]*64,[ \t]*64,[ \t]*64,)(\n#endif)"
    "\\1 128,\\2"
    _NP2_PCCORE_PATCHED
    "${_NP2_PCCORE_SRC}")
if(_NP2_PCCORE_PATCHED STREQUAL _NP2_PCCORE_SRC)
    message(FATAL_ERROR "Failed to apply !SUPPORT_FMGEN vol_midi fix to generated pccore.c")
endif()
set(_NP2_PCCORE_BEFORE "${_NP2_PCCORE_PATCHED}")
set(_NP2_PCCORE_PATCHED "#include <android/log.h>\n${_NP2_PCCORE_PATCHED}")
if(_NP2_PCCORE_PATCHED STREQUAL _NP2_PCCORE_BEFORE)
    message(FATAL_ERROR "Failed to add android/log.h to generated pccore.c")
endif()
set(_NP2_PCCORE_BEFORE "${_NP2_PCCORE_PATCHED}")
string(REPLACE
    "\twhile(pcstat.screendispflag) {"
    "\t{\n\tunsigned int _np2_frame_steps = 0;\n\twhile(pcstat.screendispflag) {\n\t\tif (++_np2_frame_steps > 200000u) {\n\t\t\t__android_log_print(ANDROID_LOG_WARN, \"NP2Core\", \"pccore_exec watchdog break: base=%d rem=%d ready=%u top=%d\", (int)CPU_BASECLOCK, (int)CPU_REMCLOCK, (unsigned)g_nevent.readyevents, g_nevent.readyevents ? (int)g_nevent.level[0] : -1);\n\t\t\tpcstat.screendispflag = 0;\n\t\t\tbreak;\n\t\t}"
    _NP2_PCCORE_PATCHED
    "${_NP2_PCCORE_PATCHED}")
if(_NP2_PCCORE_PATCHED STREQUAL _NP2_PCCORE_BEFORE)
    message(FATAL_ERROR "Failed to add frame step watchdog in generated pccore.c")
endif()
set(_NP2_PCCORE_BEFORE "${_NP2_PCCORE_PATCHED}")
string(REPLACE
    "\t\tnevent_progress();\n#if defined(SUPPORT_ASYNC_CPU)\n\t\tpccore_asynccpu();\n#endif\n\t}\n#if defined(SUPPORT_ASYNC_CPU)\n\tasynccpu_lateflag = 0;"
    "\t\tnevent_progress();\n#if defined(SUPPORT_ASYNC_CPU)\n\t\tpccore_asynccpu();\n#endif\n\t}\n\t}\n#if defined(SUPPORT_ASYNC_CPU)\n\tasynccpu_lateflag = 0;"
    _NP2_PCCORE_PATCHED
    "${_NP2_PCCORE_PATCHED}")
if(_NP2_PCCORE_PATCHED STREQUAL _NP2_PCCORE_BEFORE)
    message(FATAL_ERROR "Failed to close frame step watchdog block in generated pccore.c")
endif()
set(_NP2_PCCORE_BEFORE "${_NP2_PCCORE_PATCHED}")
string(REPLACE
    "\t\tpic_irq();\n#if defined(SUPPORT_IA32_HAXM)"
    "\t\tpic_irq();\n\t\tif (!pcstat.screendispflag) break;\n#if defined(SUPPORT_IA32_HAXM)"
    _NP2_PCCORE_PATCHED
    "${_NP2_PCCORE_PATCHED}")
if(_NP2_PCCORE_PATCHED STREQUAL _NP2_PCCORE_BEFORE)
    message(FATAL_ERROR "Failed to apply pic_irq screendispflag guard to generated pccore.c")
endif()
set(NP2_PCCORE_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_pccore_nofmgen.c")
file(WRITE "${NP2_PCCORE_GEN}" "${_NP2_PCCORE_PATCHED}")

# Work around upstream NP2kai nevent.c zero/negative event clock hangs.
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/nevent.c")
file(READ "${NP2_DIR}/nevent.c" _NP2_NEVENT_SRC)
string(REPLACE "\r\n" "\n" _NP2_NEVENT_PATCHED "${_NP2_NEVENT_SRC}")

set(_NP2_BEFORE "${_NP2_NEVENT_PATCHED}")
string(REPLACE
    "\tCPU_CLOCK += CPU_BASECLOCK;"
    "\tif (CPU_BASECLOCK < 1)\n\t{\n\t\tCPU_BASECLOCK = 1;\n\t}\n\tCPU_CLOCK += CPU_BASECLOCK;"
    _NP2_NEVENT_PATCHED
    "${_NP2_NEVENT_PATCHED}")
if(_NP2_NEVENT_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clamp CPU_BASECLOCK in nevent_progress")
endif()

set(_NP2_BEFORE "${_NP2_NEVENT_PATCHED}")
string(REPLACE
    "\tclk = CPU_BASECLOCK - CPU_REMCLOCK;"
    "\tclk = CPU_BASECLOCK - CPU_REMCLOCK;\n\tif (eventclock < 1)\n\t{\n\t\teventclock = 1;\n\t}"
    _NP2_NEVENT_PATCHED
    "${_NP2_NEVENT_PATCHED}")
if(_NP2_NEVENT_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clamp eventclock in nevent_set")
endif()

set(_NP2_BEFORE "${_NP2_NEVENT_PATCHED}")
string(REPLACE
    "\telse\n\t{\n\t\titem->clock += eventclock;\n\t}\n#if 0"
    "\telse\n\t{\n\t\titem->clock += eventclock;\n\t}\n\tif (item->clock < clk + 1)\n\t{\n\t\titem->clock = clk + 1;\n\t}\n\tif (item->clock < 1)\n\t{\n\t\titem->clock = 1;\n\t}\n#if 0"
    _NP2_NEVENT_PATCHED
    "${_NP2_NEVENT_PATCHED}")
if(_NP2_NEVENT_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clamp item->clock in nevent_set")
endif()

set(NP2_NEVENT_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_nevent.c")
file(WRITE "${NP2_NEVENT_GEN}" "${_NP2_NEVENT_PATCHED}")

# Work around upstream NP2kai i386c/ia32/instructions/misc_inst.c _NOP consuming 0 clocks.
list(FILTER NP2_IA32_INST_C EXCLUDE REGEX "/misc_inst\\.c$")
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/i386c/ia32/instructions/misc_inst.c")
file(READ "${NP2_DIR}/i386c/ia32/instructions/misc_inst.c" _NP2_MISC_INST_SRC)
string(REPLACE "\r\n" "\n" _NP2_MISC_INST_PATCHED "${_NP2_MISC_INST_SRC}")

set(_NP2_BEFORE "${_NP2_MISC_INST_PATCHED}")
string(REPLACE
    "void\n_NOP(void)\n{\n#if defined(SUPPORT_IA32_HAXM) && defined(USE_CUSTOM_HOOKINST)"
    "void\n_NOP(void)\n{\n\tCPU_WORKCLOCK(1);\n#if defined(SUPPORT_IA32_HAXM) && defined(USE_CUSTOM_HOOKINST)"
    _NP2_MISC_INST_PATCHED
    "${_NP2_MISC_INST_PATCHED}")
if(_NP2_MISC_INST_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to add CPU_WORKCLOCK(1) to _NOP in generated misc_inst.c")
endif()

set(NP2_MISC_INST_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_misc_inst.c")
file(WRITE "${NP2_MISC_INST_GEN}" "${_NP2_MISC_INST_PATCHED}")

# Work around upstream NP2kai i386c/ia32/interface.c: pic_irq() invokes ia32_interrupt()
# outside ia32(), so any Protected-Mode/VM86 exception or panic calls siglongjmp() into an
# already-returned ia32() stack frame (fatal on ARM64).
list(FILTER NP2_IA32_C EXCLUDE REGEX "/interface\\.c$")
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/i386c/ia32/interface.c")
file(READ "${NP2_DIR}/i386c/ia32/interface.c" _NP2_IA32_IF_SRC)
string(REPLACE "\r\n" "\n" _NP2_IA32_IF_PATCHED "${_NP2_IA32_IF_SRC}")

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "#include <ia32/instructions/fpu/fp.h>\n"
    "#include <ia32/instructions/fpu/fp.h>\n#include <android/log.h>\nstatic volatile int s_ia32_jmpbuf_valid = 0;\n"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to add s_ia32_jmpbuf_valid header to generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\tswitch (sigsetjmp(exec_1step_jmpbuf, 1)) {"
    "\ts_ia32_jmpbuf_valid = 1;\n\tswitch (sigsetjmp(exec_1step_jmpbuf, 0)) {"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to set s_ia32_jmpbuf_valid before sigsetjmp in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\tcase 1:\n\t\tVERBOSE((\"ia32: return from exception\"));\n\t\tbreak;"
    "\tcase 1:\n\t\tVERBOSE((\"ia32: return from exception\"));\n\t\tif (CPU_REMCLOCK <= 0) {\n\t\t\ts_ia32_jmpbuf_valid = 0;\n\t\t\treturn;\n\t\t}\n\t\tbreak;"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to guard CPU_REMCLOCK on exception return in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\tcase 2:\n\t\tVERBOSE((\"ia32: return from panic\"));\n\t\treturn;"
    "\tcase 2:\n\t\tVERBOSE((\"ia32: return from panic\"));\n\t\ts_ia32_jmpbuf_valid = 0;\n\t\treturn;"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clear s_ia32_jmpbuf_valid on panic return in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\t\t} while (CPU_REMCLOCK > 0);\n\t}\n\n}\n"
    "\t\t} while (CPU_REMCLOCK > 0);\n\t}\n\ts_ia32_jmpbuf_valid = 0;\n}\n"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clear s_ia32_jmpbuf_valid at end of ia32() in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\t} while (CPU_REMCLOCK > 0);\n}\n//#pragma optimize(\"\", on)"
    "\t} while (CPU_REMCLOCK > 0);\n\ts_ia32_jmpbuf_valid = 0;\n}\n//#pragma optimize(\"\", on)"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clear s_ia32_jmpbuf_valid at end of ia32_step() in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\t{\n\t\tif (!soft) {\n\t\t\tINTERRUPT(vect, INTR_TYPE_EXTINTR);\n\t\t} else {\n\t\t\tif (CPU_STAT_PM && CPU_STAT_VM86 && CPU_STAT_IOPL < CPU_IOPL3) {\n\t\t\t\tVERBOSE((\"ia32_interrupt: VM86 && IOPL < 3 && INTn\"));\n\t\t\t\tEXCEPTION(GP_EXCEPTION, 0);\n\t\t\t}\n\t\t\tINTERRUPT(vect, INTR_TYPE_SOFTINTR);\n\t\t}\n\t}"
    "\t{\n\t\tvolatile int local_jmp = 0;\n\t\tif (!s_ia32_jmpbuf_valid) {\n\t\t\tlocal_jmp = 1;\n\t\t\ts_ia32_jmpbuf_valid = 1;\n\t\t\tif (sigsetjmp(exec_1step_jmpbuf, 0) != 0) {\n\t\t\t\ts_ia32_jmpbuf_valid = 0;\n\t\t\t\treturn;\n\t\t\t}\n\t\t}\n\t\tif (!soft) {\n\t\t\tINTERRUPT(vect, INTR_TYPE_EXTINTR);\n\t\t} else {\n\t\t\tif (CPU_STAT_PM && CPU_STAT_VM86 && CPU_STAT_IOPL < CPU_IOPL3) {\n\t\t\t\tVERBOSE((\"ia32_interrupt: VM86 && IOPL < 3 && INTn\"));\n\t\t\t\tEXCEPTION(GP_EXCEPTION, 0);\n\t\t\t}\n\t\t\tINTERRUPT(vect, INTR_TYPE_SOFTINTR);\n\t\t}\n\t\tif (local_jmp) {\n\t\t\ts_ia32_jmpbuf_valid = 0;\n\t\t}\n\t}"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to guard ia32_interrupt sigsetjmp frame in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\tmsgbox(\"ia32_panic\", buf);\n"
    "\t__android_log_print(ANDROID_LOG_ERROR, \"NP2Core\", \"ia32_panic: %s\", buf);\n\tmsgbox(\"ia32_panic\", buf);\n"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to add logcat logging to ia32_panic in generated interface.c")
endif()

set(_NP2_BEFORE "${_NP2_IA32_IF_PATCHED}")
string(REPLACE
    "\tsiglongjmp(exec_1step_jmpbuf, 2);\n"
    "\tif (s_ia32_jmpbuf_valid) {\n\t\tsiglongjmp(exec_1step_jmpbuf, 2);\n\t}\n\treturn;\n"
    _NP2_IA32_IF_PATCHED
    "${_NP2_IA32_IF_PATCHED}")
if(_NP2_IA32_IF_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to guard siglongjmp in ia32_panic in generated interface.c")
endif()

set(NP2_IA32_INTERFACE_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_ia32_interface.c")
file(WRITE "${NP2_IA32_INTERFACE_GEN}" "${_NP2_IA32_IF_PATCHED}")

# Work around upstream NP2kai sound/cs4231c.c: unsigned underflow (~4B loop ANR) in dmac_getdata_(),
# out-of-bounds dmac.dmach + cs4231.dmach write when cs4231.dmach == 0xff, and non-positive nevent clock.
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/sound/cs4231c.c")
file(READ "${NP2_DIR}/sound/cs4231c.c" _NP2_CS4231_SRC)
string(REPLACE "\r\n" "\n" _NP2_CS4231_PATCHED "${_NP2_CS4231_SRC}")

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\t\tif (cs4231.dmach != 0xff && !(cs4231.reg.iface & PPIO)) {"
    "\t\tif (cs4231.dmach < 4 && !(cs4231.reg.iface & PPIO)) {"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to bounds-check cs4231.dmach in cs4231_dma")
endif()

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\t\t\t\tnevent_set(NEVENT_CS4231, pccore.realclock / cs4231cfg.rate * playcountsmp_Ictl, cs4231_dma, NEVENT_RELATIVE);"
    "\t\t\t\t{\n\t\t\t\t\tSINT32 nextclk = (SINT32)(pccore.realclock / cs4231cfg.rate * playcountsmp_Ictl);\n\t\t\t\t\tif (nextclk < 1) nextclk = 1;\n\t\t\t\t\tnevent_set(NEVENT_CS4231, nextclk, cs4231_dma, NEVENT_RELATIVE);\n\t\t\t\t}"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to clamp nextclk in cs4231_dma")
endif()

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\tdmach = dmac.dmach + cs4231.dmach;\n\tmodify = ((UINT8 *)&cs4231.reg)[idx] ^ dat;"
    "\tdmach = (cs4231.dmach < 4) ? (dmac.dmach + cs4231.dmach) : NULL;\n\tmodify = ((UINT8 *)&cs4231.reg)[idx] ^ dat;"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to guard dmach pointer in cs4231_control")
endif()

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\t\t// DMA読み取り位置を戻す\n\t\tdmach->adrs.d = dmach->startaddr;"
    "\t\t// DMA読み取り位置を戻す\n\t\tif (dmach) {\n\t\t\tdmach->adrs.d = dmach->startaddr;\n\t\t}"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to null-check dmach->adrs.d write in cs4231_control")
endif()

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\t\t\tif (cs4231.dmach != 0xff) {"
    "\t\t\tif (cs4231.dmach < 4) {"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to bounds-check cs4231.dmach in CS4231REG_INTERFACE")
endif()

set(_NP2_BEFORE "${_NP2_CS4231_PATCHED}")
string(REPLACE
    "\t\t\tint playcount = ((cs4231.reg.playcount[1]|(cs4231.reg.playcount[0] << 8))) * cs4231_playcountshift[cs4231.reg.datafmt >> 4]+4; // PI割り込みを発生させるサンプル数(Playback Base register) * サンプルあたりのバイト数\n\t\t\tif(cs4231.totalsample + (SINT32)leng > playcount){\n\t\t\t\t// DMA再生サンプル数カウンタ(Playback DMA count register)がPI割り込みを発生させるサンプル数(Playback Base register)を超えないように調整\n\t\t\t\tleng = playcount - cs4231.totalsample;\n\t\t\t}"
    "\t\t\tint playcount = ((cs4231.reg.playcount[1]|(cs4231.reg.playcount[0] << 8))) * cs4231_playcountshift[cs4231.reg.datafmt >> 4] + 4;\n\t\t\tif (playcount < 4) {\n\t\t\t\tplaycount = 4;\n\t\t\t}\n\t\t\tif (cs4231.totalsample >= playcount) {\n\t\t\t\tcs4231.totalsample = 0;\n\t\t\t\tif ((cs4231.reg.pinctrl & IEN) && (cs4231.dmairq != 0xff)) {\n\t\t\t\t\tcs4231.intflag |= INt;\n\t\t\t\t\tcs4231.reg.featurestatus |= PI;\n\t\t\t\t\tpic_setirq(cs4231.dmairq);\n\t\t\t\t}\n\t\t\t\tbreak;\n\t\t\t}\n\t\t\tif (cs4231.totalsample + (SINT32)leng > playcount) {\n\t\t\t\tleng = (UINT)(playcount - cs4231.totalsample);\n\t\t\t}"
    _NP2_CS4231_PATCHED
    "${_NP2_CS4231_PATCHED}")
if(_NP2_CS4231_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to guard unsigned underflow in cs4231 dmac_getdata_")
endif()

set(NP2_CS4231C_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_cs4231c.c")
file(WRITE "${NP2_CS4231C_GEN}" "${_NP2_CS4231_PATCHED}")

# Work around upstream NP2kai cbus/ideio.c calling exit(1) on unknown ATA commands.
list(FILTER NP2_CBUS_C EXCLUDE REGEX "/ideio\\.c$")
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${NP2_DIR}/cbus/ideio.c")
file(READ "${NP2_DIR}/cbus/ideio.c" _NP2_IDEIO_SRC)
string(REPLACE "\r\n" "\n" _NP2_IDEIO_PATCHED "${_NP2_IDEIO_SRC}")
set(_NP2_IDEIO_PATCHED "#include <android/log.h>\n${_NP2_IDEIO_PATCHED}")

set(_NP2_BEFORE "${_NP2_IDEIO_PATCHED}")
string(REPLACE
    "\tmsgbox(\"ide_panic\", buf);\n\texit(1);"
    "\t__android_log_print(ANDROID_LOG_ERROR, \"NP2Core\", \"ide_panic: %s\", buf);\n\tmsgbox(\"ide_panic\", buf);"
    _NP2_IDEIO_PATCHED
    "${_NP2_IDEIO_PATCHED}")
if(_NP2_IDEIO_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to remove exit(1) from ideio.c panic()")
endif()

set(_NP2_BEFORE "${_NP2_IDEIO_PATCHED}")
string(REPLACE
    "\t\t\tpanic(\"ideio: unknown command %.2x\", dat);"
    "\t\t\tpanic(\"ideio: unknown command %.2x\", dat);\n\t\t\tcmdabort(drv);"
    _NP2_IDEIO_PATCHED
    "${_NP2_IDEIO_PATCHED}")
if(_NP2_IDEIO_PATCHED STREQUAL _NP2_BEFORE)
    message(FATAL_ERROR "Failed to add cmdabort(drv) on unknown ATA command in ideio.c")
endif()

set(NP2_IDEIO_GEN "${CMAKE_CURRENT_BINARY_DIR}/np2_ideio.c")
file(WRITE "${NP2_IDEIO_GEN}" "${_NP2_IDEIO_PATCHED}")

set(NP2_CORE_C_SOURCES
    "${NP2_DIR}/calendar.c"
    "${NP2_DIR}/keystat.c"
    "${NP2_NEVENT_GEN}"
    "${NP2_PCCORE_GEN}"
    "${NP2_DIR}/statsave.c"
    "${NP2_DIR}/timing.c"
    "${NP2_DIR}/debugsnapshot.c"
    "${NP2_DIR}/debugsub386.c"
    "${NP2_DIR}/np2_thread.c"
    "${NP2_DIR}/np2_tickcount.c"
    ${NP2_BIOS_C}
    ${NP2_CBUS_C}
    "${NP2_IDEIO_GEN}"
    ${NP2_CODECNV_C}
    ${NP2_COMMON_C}
    ${NP2_DISKIMG_C}
    "${NP2_DIR}/diskimage/cd/cdd_ccd.c"
    "${NP2_DIR}/diskimage/cd/cdd_cue.c"
    "${NP2_DIR}/diskimage/cd/cdd_iso.c"
    "${NP2_DIR}/diskimage/cd/cdd_mds.c"
    "${NP2_DIR}/diskimage/cd/cdd_nrg.c"
    ${NP2_DISKIMG_FD_C}
    ${NP2_EMBED_C}
    ${NP2_EMBED_MENU_C}
    ${NP2_EMBED_MENUBASE_C}
    ${NP2_FDD_C}
    ${NP2_FONT_C}
    "${NP2_DIR}/generic/cmjasts.c"
    "${NP2_DIR}/generic/cmndraw.c"
    "${NP2_DIR}/generic/cmver.c"
    "${NP2_DIR}/generic/dipswbmp.c"
    "${NP2_DIR}/generic/hostdrv.c"
    "${NP2_DIR}/generic/hostdrvs.c"
    "${NP2_DIR}/generic/keydisp.c"
    "${NP2_DIR}/generic/memdbg32.c"
    "${NP2_DIR}/generic/np2info.c"
    "${NP2_DIR}/generic/softkbd.c"
    "${NP2_DIR}/generic/unasm.c"
    ${NP2_IO_C}
    ${NP2_IO_PCI_C}
    ${NP2_LIO_C}
    ${NP2_MEM_C}
    # sdl/*.c excluding np2.c, scrnmng.c, soundmng.c, joymng.c, sysmng.c (replaced by np2_android_platform.c) and dosio.c (replaced by android_dosio.c)
    "${NP2_DIR}/sdl/cmmidi.c"
    "${NP2_DIR}/sdl/cmserial.c"
    "${NP2_DIR}/sdl/commng.c"
    "${NP2_DIR}/sdl/fontmng.c"
    "${NP2_DIR}/sdl/ini.c"
    "${NP2_DIR}/sdl/inputmng.c"
    "${NP2_DIR}/sdl/kbtrans.c"
    "${NP2_DIR}/sdl/mousemng.c"
    "${NP2_DIR}/sdl/sysmenu.c"
    "${NP2_DIR}/sdl/taskmng.c"
    "${NP2_DIR}/sdl/timemng.c"
    "${NP2_DIR}/sdl/trace.c"
    # sound
    "${NP2_DIR}/sound/adpcmc.c"
    "${NP2_DIR}/sound/adpcmg.c"
    "${NP2_DIR}/sound/beepc.c"
    "${NP2_DIR}/sound/beepg.c"
    "${NP2_CS4231C_GEN}"
    "${NP2_DIR}/sound/cs4231g.c"
    "${NP2_DIR}/sound/ct1741c.c"
    "${NP2_DIR}/sound/ct1741g.c"
    "${NP2_DIR}/sound/fmboard.c"
    "${NP2_DIR}/sound/opl3.c"
    "${NP2_DIR}/sound/oplgenc.c"
    "${NP2_DIR}/sound/oplgeng.c"
    "${NP2_DIR}/sound/opngenc.c"
    "${NP2_DIR}/sound/opngeng.c"
    "${NP2_DIR}/sound/opna.c"
    # sound/opntimer.c is replaced by android_opntimer.c for BGM-normal fast-forward
    "${NP2_DIR}/sound/pcm86c.c"
    "${NP2_DIR}/sound/pcm86g.c"
    "${NP2_DIR}/sound/pcmmix.c"
    "${NP2_DIR}/sound/psggenc.c"
    "${NP2_DIR}/sound/psggeng.c"
    "${NP2_DIR}/sound/rhythmc.c"
    "${NP2_DIR}/sound/s98.c"
    "${NP2_DIR}/sound/sndcsec.c"
    "${NP2_DIR}/sound/sound.c"
    "${NP2_DIR}/sound/soundrom.c"
    "${NP2_DIR}/sound/tms3631c.c"
    "${NP2_DIR}/sound/tms3631g.c"
    ${NP2_SOUND_GETSND_C}
    ${NP2_SOUND_VERMOUTH_C}
    ${NP2_TRAP_C}
    ${NP2_VRAM_C}
    ${NP2_WAB_C}
    # CPU / FPU (SoftFloat 2c/3e BSD/UCB only; GPL dosbox-fpu excluded)
    ${NP2_I386C_C}
    ${NP2_IA32_C}
    "${NP2_IA32_INTERFACE_GEN}"
    ${NP2_IA32_INST_C}
    "${NP2_MISC_INST_GEN}"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpdummy.c"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_softfloat.c"
    ${NP2_SOFTFLOAT_C}
    ${NP2_SOFTFLOAT3_C}
    ${NP2_MMX_C}
    ${NP2_SSE_C}
    ${NP2_SSE2_C}
    ${NP2_SSE3_C}
    ${NP2_SSSE3_C}
    ${NP2_SSE4_C}
    ${NP2_SSE4A_C}
    # libretro-common needed for VFS, threading, and image formats
    # GPL sdl/libretro/rsemaphore.c excluded; replaced by android_semaphore.c
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_strcasestr.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_fnmatch.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_getopt.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_posix_string.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_snprintf.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_strl.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/compat_vscprintf.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/compat/fopen_utf8.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/encodings/encoding_crc32.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/encodings/encoding_utf.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/features/features_cpu.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/config_file.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/config_file_userdata.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/file_path.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/file_path_io.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/retro_dirent.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/nbio/nbio_intf.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/nbio/nbio_stdio.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/file/nbio/nbio_unixmmap.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/formats/bmp/rbmp.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/formats/bmp/rbmp_encode.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/lists/dir_list.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/lists/file_list.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/lists/string_list.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/lists/vector_list.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/rthreads/rthreads.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/streams/file_stream.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/streams/file_stream_transforms.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/streams/interface_stream.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/streams/memory_stream.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/string/stdstring.c"
    "${NP2_DIR}/sdl/libretro/libretro-common/vfs/vfs_implementation.c"
)

set(NP2_CORE_CXX_SOURCES
    ${NP2_MAMEBSD_CXX}
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_softfloat3.cpp"
)

set(ANDROID_PLATFORM_SOURCES
    android_dosio.c
    android_opntimer.c
    android_semaphore.c
    np2_android_platform.c
    AndroidDraw.cpp
    AndroidSound.cpp
    AndroidCore.cpp
    GLRenderer.cpp
    jni_bridge.cpp
)

add_library(np2android SHARED
    ${NP2_CORE_C_SOURCES}
    ${NP2_CORE_CXX_SOURCES}
    ${ANDROID_PLATFORM_SOURCES}
)

# NOTE — State Save (.np2) Binary Compatibility Freeze:
# Keep the core SUPPORT_* / USE_* / CPUCORE_* compile definitions below frozen
# across future releases. Changing them alters NP2kai statsave struct layouts
# and breaks compatibility with existing .np2 state save files.
target_compile_definitions(np2android PRIVATE
    __LIBRETRO__
    NDEBUG
    _NDEBUG
    BIOS_IO_EMULATION
    OSLANG_UTF8
    OSLINEBREAK_CRLF
    SUPPORT_8BPP
    SUPPORT_16BPP
    SUPPORT_24BPP
    SUPPORT_32BPP
    SUPPORT_CL_GD5430
    SUPPORT_CRT15KHZ
    SUPPORT_FAST_MEMORYCHECK
    SUPPORT_GPIB
    SUPPORT_HRTIMER
    SUPPORT_KAI_IMAGES
    SUPPORT_LARGE_HDD
    SUPPORT_NORMALDISP
    SUPPORT_PC9861K
    SUPPORT_PX
    SUPPORT_RESUME
    SUPPORT_RS232C_FIFO
    SUPPORT_S98
    SUPPORT_SCSI
    SUPPORT_SMPU98
    SUPPORT_SOFTKBD=0
    SUPPORT_SOUND_SB16
    SUPPORT_STATSAVE=10
    SUPPORT_UTF8
    SUPPORT_V30EXT
    SUPPORT_V30ORIGINAL
    SUPPORT_VIDEOFILTER
    SUPPORT_VPCVHD
    SUPPORT_WAB
    USE_MAME
    USE_MAME_BSD
    VAEG_FIX
    VERMOUTH_LIB
    SUPPORT_DEBUGSS
    CPUCORE_IA32
    IA32_PAGING_EACHSIZE
    IA32_REBOOT_ON_PANIC
    SUPPORT_CRT31KHZ
    SUPPORT_PC9801_119
    SUPPORT_PC9821
    SUPPORT_IDEIO
    SUPPORT_LARGE_MEMORY
    SUPPORT_PEGC
    SUPPORT_VGA_MODEX
    SUPPORT_GAMEPORT
    SUPPORT_IDEIO_48BIT
    SUPPORT_FPU_SOFTFLOAT3
    SUPPORT_PCI
    USE_FPU
    USE_MMX
    USE_3DNOW
    USE_SSE
    USE_SSE2
    USE_SSE3
    USE_SSSE3
    USE_SSE4_1
    USE_SSE4_2
    USE_SSE4A
    USE_TSC
    USE_FASTPAGING
    USE_VME
    SUPPORT_MEMDBG32
    SUPPORT_NP2_THREAD
    SUPPORT_NP2_TICKCOUNT
    NP2KAI_GIT_TAG="0.86"
    NP2KAI_GIT_HASH="android"
)

target_compile_options(np2android PRIVATE
    -fsigned-char
    -fno-strict-overflow
    $<$<COMPILE_LANGUAGE:CXX>:-fno-sized-deallocation -Wno-write-strings -Wno-invalid-offsetof -Wno-unused-parameter -Wno-sign-compare -Wno-deprecated-declarations -Wno-missing-braces -Wno-c++11-narrowing>
    $<$<COMPILE_LANGUAGE:C>:-Wno-implicit-function-declaration -Wno-incompatible-pointer-types -Wno-incompatible-function-pointer-types -Wno-int-conversion -Wno-unused-parameter -Wno-deprecated-non-prototype -Wno-switch>
)

find_library(log-lib log)
find_library(android-lib android)
find_library(gles3-lib GLESv3)
find_library(aaudio-lib aaudio)

target_link_libraries(np2android
    ${log-lib}
    ${android-lib}
    ${gles3-lib}
    ${aaudio-lib}
    m
)
