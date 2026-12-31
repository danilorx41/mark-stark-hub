package com.danilo.starkgamehub;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Catálogo universal de sistemas/emuladores do M.A.R.K (v16).
 *
 * Sistema novo = uma entrada aqui, sem espalhar código pelo app:
 * nome, extensões (únicas e compartilhadas), nomes de pasta que
 * identificam o sistema, emuladores conhecidos (pacote + modo de
 * abertura), core do RetroArch e pasta de capas do Libretro.
 *
 * Modos de abertura (mesmos valores usados no MainActivity):
 *  view      ACTION_VIEW com o URI do arquivo
 *  bootPath  ACTION_MAIN + extra bootPath (AetherSX2/NetherSX2)
 *  gamePath  ACTION_VIEW + extra GamePath (Azahar/Citra)
 *  ppsspp    ACTION_VIEW + Args do PPSSPP
 *  explus    ACTION_VIEW + extra Uri (família EX Plus Alpha / .emu)
 *  dolphin   ACTION_MAIN + extra AutoStartFile (Dolphin)
 *  retroarch RetroActivityFuture + extras ROM/LIBRETRO
 *  vita3k    activity Emulator + AppStartParameters {"-r", titleId}
 *  switch    ACTION_VIEW com o URI (linhagem Yuzu/Eden)
 *  open      só abrir o app
 *  retrogb   GBA Emulator: Retro Gameboy: VIEW + automação que
 *            toca no jogo já importado na biblioteca dele (Mark 27;
 *            o VIEW sozinho só caía na tela inicial dele)
 *  agba      aGBA (port não oficial do mGBA, Mark 28): tenta a
 *            activity de jogo dele com o ID determinístico da ROM;
 *            na versão atual ela não é exportada, então cai para a
 *            biblioteca dele + automação que toca no jogo
 *
 * O M.A.R.K não fornece ROMs, BIOS, chaves nem fontes: só organiza e
 * abre os arquivos que o usuário já tem, nos emuladores que ele
 * instalou.
 */
class Catalog {

    static final String MODE_VIEW = "view";
    static final String MODE_BOOTPATH = "bootPath";
    static final String MODE_GAMEPATH = "gamePath";
    static final String MODE_PPSSPP = "ppsspp";
    static final String MODE_EXPLUS = "explus";
    static final String MODE_DOLPHIN = "dolphin";
    static final String MODE_RETROARCH = "retroarch";
    static final String MODE_VITA3K = "vita3k";
    static final String MODE_SWITCH = "switch";
    static final String MODE_OPEN = "open";
    static final String MODE_RETRO_GAMEBOY = "retrogb";
    static final String PKG_RETRO_GAMEBOY =
            "gba.game.emulator.metaverse";
    static final String MODE_AGBA = "agba";
    static final String PKG_AGBA = "dev.neofodere.agba";
    static final String ACT_AGBA =
            "dev.neofodere.agba.emulator.EmulatorActivity";

    /** Sistema ainda não identificado (extensão ambígua sem pista). */
    static final String SYS_UNKNOWN = "JOGO";
    /** Pasta de PS3: não é sistema jogável no celular, só explicação. */
    static final String SYS_PS3 = "PS3";

    static final String[] RETROARCH_PKGS = {
            "com.retroarch", "com.retroarch.aarch64", "com.retroarch.ra32"};
    static final String[] RETROARCH_LABELS = {
            "RetroArch", "RetroArch 64", "RetroArch 32"};

    /** Um emulador conhecido de um sistema. */
    static class EmuDef {
        final String pkg;
        final String label;
        final String mode;
        final int priority; // menor = preferido no automático
        final String[] activities;

        EmuDef(String pkg, String label, String mode, int priority,
               String... activities) {
            this.pkg = pkg;
            this.label = label;
            this.mode = mode;
            this.priority = priority;
            this.activities = activities;
        }
    }

    /** Reconhecimento de emulador desconhecido pelo nome/pacote. */
    static class Heuristic {
        final String keyword;
        final String mode;
        final String[] activities;

        Heuristic(String keyword, String mode, String... activities) {
            this.keyword = keyword;
            this.mode = mode;
            this.activities = activities;
        }
    }

    /** Um sistema do catálogo. */
    static class SysDef {
        final String id;          // guardado no item (ex.: "PSP", "MD")
        final String display;     // nome curto (selo/filtro)
        final String full;        // nome completo (menus)
        final String thumbFolder; // pasta no Libretro thumbnails
        final String retroCore;   // arquivo do core, ou null se não há
                                  // core de Android confiável
        final String installHint; // o que instalar se nada for achado
        final String[] uniqueExts;   // extensão que só é deste sistema
        final String[] folderAliases; // nomes de pasta identificadores
        final EmuDef[] emulators;     // próprios, em ordem de preferência
        final Heuristic[] heuristics;

        SysDef(String id, String display, String full, String thumbFolder,
               String retroCore, String installHint, String[] uniqueExts,
               String[] folderAliases, EmuDef[] emulators,
               Heuristic[] heuristics) {
            this.id = id;
            this.display = display;
            this.full = full;
            this.thumbFolder = thumbFolder;
            this.retroCore = retroCore;
            this.installHint = installHint;
            this.uniqueExts = uniqueExts;
            this.folderAliases = folderAliases;
            this.emulators = emulators;
            this.heuristics = heuristics;
        }
    }

    private static String[] s(String... values) {
        return values;
    }

    private static final String ACT_PPSSPP = "org.ppsspp.ppsspp.PpssppActivity";
    private static final String ACT_AETHER =
            "xyz.aethersx2.android.EmulationActivity";
    private static final String ACT_CITRA =
            "org.citra.citra_emu.activities.EmulationActivity";
    private static final String ACT_EXPLUS = "com.imagine.BaseActivity";
    private static final String ACT_DOLPHIN =
            "org.dolphinemu.dolphinemu.ui.main.MainActivity";

    private static List<SysDef> cache = null;

    /** Todos os sistemas, na ordem de exibição dos menus/filtros. */
    static List<SysDef> all() {
        if (cache != null) return cache;
        List<SysDef> list = new ArrayList<SysDef>();

        list.add(new SysDef("PSP", "PSP", "PSP (PlayStation Portable)",
                "Sony - PlayStation Portable", "ppsspp_libretro_android.so",
                "Instale o PPSSPP (ou o RetroArch com o core PPSSPP)",
                s("cso", "zso"),
                s("psp", "playstationportable"),
                new EmuDef[]{
                        new EmuDef("org.ppsspp.ppsspp", "PPSSPP",
                                MODE_PPSSPP, 10, ACT_PPSSPP),
                        new EmuDef("org.ppsspp.ppssppgold", "PPSSPP Gold",
                                MODE_PPSSPP, 11, ACT_PPSSPP),
                        new EmuDef("org.ppsspp.ppsspplegacy", "PPSSPP Legacy",
                                MODE_PPSSPP, 12, ACT_PPSSPP),
                },
                new Heuristic[]{
                        new Heuristic("ppsspp", MODE_PPSSPP, ACT_PPSSPP),
                }));

        // PS Vita: o Vita3K abre jogo já instalado pelo title ID
        // (AppStartParameters {"-r", "PCSE00546"}), como os frontends
        // fazem com o arquivo .psvita (texto com o title ID dentro).
        // .vpk/.pkg são pacotes de instalação: entram na grade, mas só
        // abrem direto se der para achar o title ID; senão o M.A.R.K
        // abre o Vita3K e avisa para instalar lá dentro primeiro.
        list.add(new SysDef("VITA", "PS Vita", "PS Vita (PlayStation Vita)",
                "Sony - PlayStation Vita", null,
                "Instale o Vita3K (jogo de Vita precisa estar instalado "
                        + "dentro dele, com firmware do seu aparelho)",
                s("vpk", "psvita", "vci"),
                s("psvita", "playstationvita", "vita"),
                new EmuDef[]{
                        new EmuDef("org.vita3k.emulator", "Vita3K",
                                MODE_VITA3K, 10,
                                "org.vita3k.emulator.Emulator"),
                        new EmuDef("com.sbro.emucorev", "EmuCoreV (Vita3K)",
                                MODE_VITA3K, 11,
                                "com.sbro.emucorev.core.vita.Emulator"),
                },
                new Heuristic[]{
                        new Heuristic("vita3k", MODE_VITA3K,
                                "org.vita3k.emulator.Emulator"),
                        new Heuristic("emucorev", MODE_VITA3K,
                                "com.sbro.emucorev.core.vita.Emulator"),
                }));

        // PS2: o core LRPS2 do RetroArch é x86_64 e não existe para
        // Android/ARM, então não há fallback RetroArch aqui — só
        // emulador próprio, sem prometer o que não roda.
        list.add(new SysDef("PS2", "PS2", "PS2 (PlayStation 2)",
                "Sony - PlayStation 2", null,
                "Instale o ARMSX2 ou o NetherSX2 (o RetroArch não tem "
                        + "core de PS2 para Android)",
                s(),
                s("ps2", "playstation2"),
                new EmuDef[]{
                        new EmuDef("xyz.aethersx2.android",
                                "AetherSX2 / NetherSX2", MODE_BOOTPATH, 10,
                                ACT_AETHER),
                        new EmuDef("xyz.trizle.nethersx2", "NetherSX2",
                                MODE_BOOTPATH, 11, ACT_AETHER),
                        new EmuDef("xyz.aethersx2.tturnip",
                                "NetherSX2 (Turnip)", MODE_BOOTPATH, 12,
                                ACT_AETHER),
                        new EmuDef("xyz.aethersx2.custom",
                                "AetherSX2 (custom)", MODE_BOOTPATH, 13,
                                ACT_AETHER),
                        new EmuDef("come.nanodata.armsx2", "ARMSX2", MODE_VIEW,
                                14, "com.armsx2.MainActivity",
                                "kr.co.iefriends.pcsx2.MainActivity"),
                        new EmuDef("com.armsx2", "ARMSX2", MODE_VIEW, 15,
                                "com.armsx2.MainActivity",
                                "kr.co.iefriends.pcsx2.MainActivity"),
                        new EmuDef("come.nanodata.armsx2.debug",
                                "ARMSX2 (debug)", MODE_VIEW, 16,
                                "com.armsx2.MainActivity",
                                "kr.co.iefriends.pcsx2.MainActivity"),
                        new EmuDef("org.purei.play", "Play!", MODE_VIEW, 20),
                        new EmuDef("com.damonplay.damonps2.free", "DamonPS2",
                                MODE_VIEW, 21),
                },
                new Heuristic[]{
                        new Heuristic("armsx2", MODE_VIEW,
                                "com.armsx2.MainActivity",
                                "kr.co.iefriends.pcsx2.MainActivity"),
                        new Heuristic("aethersx2", MODE_BOOTPATH, ACT_AETHER),
                        new Heuristic("nethersx2", MODE_BOOTPATH, ACT_AETHER),
                        new Heuristic("damonps2", MODE_VIEW),
                        new Heuristic("pcsx2", MODE_VIEW),
                }));

        list.add(new SysDef("PS1", "PS1", "PS1 (PlayStation)",
                "Sony - PlayStation", "pcsx_rearmed_libretro_android.so",
                "Instale o DuckStation ou o ePSXe (ou o RetroArch com o "
                        + "core PCSX ReARMed)",
                s(),
                s("ps1", "psx", "psone", "playstation1", "playstation"),
                new EmuDef[]{
                        new EmuDef("com.github.stenzek.duckstation",
                                "DuckStation", MODE_VIEW, 10),
                        new EmuDef("com.epsxe.ePSXe", "ePSXe", MODE_VIEW, 11),
                },
                new Heuristic[]{
                        new Heuristic("duckstation", MODE_VIEW),
                        new Heuristic("epsxe", MODE_VIEW),
                        new Heuristic("fpse", MODE_VIEW),
                }));

        list.add(new SysDef("3DS", "3DS", "Nintendo 3DS",
                "Nintendo - Nintendo 3DS", "citra_libretro_android.so",
                "Instale o Azahar (ou o RetroArch com o core Citra)",
                s("3ds", "cci", "cxi", "ncch", "3dsx", "zcci", "zcxi"),
                s("3ds", "nintendo3ds", "n3ds"),
                new EmuDef[]{
                        new EmuDef("org.azahar_emu.azahar", "Azahar",
                                MODE_GAMEPATH, 10, ACT_CITRA),
                        new EmuDef("io.github.lime3ds.android", "Lime3DS",
                                MODE_GAMEPATH, 11, ACT_CITRA),
                        new EmuDef("org.citra.citra_emu", "Citra",
                                MODE_GAMEPATH, 12, ACT_CITRA),
                        new EmuDef("org.citra.emu", "Citra MMJ",
                                MODE_GAMEPATH, 13, ACT_CITRA),
                        new EmuDef("io.github.mandarine3ds.mandarine",
                                "Mandarine", MODE_GAMEPATH, 14, ACT_CITRA),
                },
                new Heuristic[]{
                        new Heuristic("azahar", MODE_GAMEPATH, ACT_CITRA),
                        new Heuristic("citra", MODE_GAMEPATH, ACT_CITRA),
                        new Heuristic("lime3ds", MODE_GAMEPATH, ACT_CITRA),
                        new Heuristic("mandarine", MODE_GAMEPATH, ACT_CITRA),
                        new Heuristic("borked3ds", MODE_GAMEPATH, ACT_CITRA),
                        new Heuristic("panda3ds", MODE_GAMEPATH, ACT_CITRA),
                }));

        list.add(new SysDef("NDS", "NDS", "Nintendo DS",
                "Nintendo - Nintendo DS", "melondsds_libretro_android.so",
                "Instale o melonDS ou o DraStic (ou o RetroArch com o "
                        + "core melonDS DS)",
                s("nds", "dsi", "srl"),
                s("nds", "nintendods", "ds"),
                new EmuDef[]{
                        new EmuDef("me.magnum.melonds", "melonDS",
                                MODE_VIEW, 10),
                        new EmuDef("com.dsemu.drastic", "DraStic",
                                MODE_VIEW, 11),
                },
                new Heuristic[]{
                        new Heuristic("melonds", MODE_VIEW),
                        new Heuristic("drastic", MODE_VIEW),
                }));

        list.add(new SysDef("GBA", "GBA", "Game Boy Advance",
                "Nintendo - Game Boy Advance", "mgba_libretro_android.so",
                "Instale o aGBA (gratuito, port do mGBA: fodsoft.itch.io/agba), o My Boy! ou o Pizza Boy GBA (ou o RetroArch com o core mGBA)",
                s("gba", "agb"),
                s("gba", "gameboyadvance"),
                new EmuDef[]{
                        new EmuDef(PKG_AGBA, "aGBA (gratuito, mGBA)",
                                MODE_AGBA, 9, ACT_AGBA),
                        new EmuDef("com.fastemulator.gba", "My Boy!",
                                MODE_VIEW, 10),
                        new EmuDef("com.fastemulator.gbafree", "My Boy! Free",
                                MODE_VIEW, 11),
                        new EmuDef("it.dbtecno.pizzaboygbapro",
                                "Pizza Boy GBA Pro", MODE_VIEW, 12),
                        new EmuDef("it.dbtecno.pizzaboygba", "Pizza Boy GBA",
                                MODE_VIEW, 13),
                        new EmuDef("com.explusalpha.GbaEmu", "GBA.emu",
                                MODE_EXPLUS, 14, ACT_EXPLUS),
                        new EmuDef(PKG_RETRO_GAMEBOY,
                                "GBA Emulator: Retro Gameboy (gratuito)",
                                MODE_RETRO_GAMEBOY, 15),
                },
                new Heuristic[]{
                        new Heuristic("pizzaboygba", MODE_VIEW),
                        new Heuristic("gba.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("myboy", MODE_VIEW),
                        new Heuristic("my boy", MODE_VIEW),
                        new Heuristic("dev.neofodere", MODE_AGBA, ACT_AGBA),
                        new Heuristic("agba", MODE_AGBA, ACT_AGBA),
                        new Heuristic("retro gameboy", MODE_RETRO_GAMEBOY),
                        new Heuristic("gba.game.emulator", MODE_RETRO_GAMEBOY),
                }));

        list.add(new SysDef("GBC", "GBC", "Game Boy Color",
                "Nintendo - Game Boy Color", "gambatte_libretro_android.so",
                "Instale o aGBA (gratuito, port do mGBA: fodsoft.itch.io/agba), o My OldBoy! ou o Pizza Boy GBC (ou o RetroArch com o core Gambatte)",
                s("gbc", "cgb"),
                s("gbc", "gameboycolor"),
                new EmuDef[]{
                        new EmuDef(PKG_AGBA, "aGBA (gratuito, mGBA)",
                                MODE_AGBA, 9, ACT_AGBA),
                        new EmuDef("com.fastemulator.gbc", "My OldBoy!",
                                MODE_VIEW, 10),
                        new EmuDef("com.fastemulator.gbcfree",
                                "My OldBoy! Free", MODE_VIEW, 11),
                        new EmuDef("it.dbtecno.pizzaboy", "Pizza Boy GBC",
                                MODE_VIEW, 12),
                        new EmuDef("com.explusalpha.GbcEmu", "GBC.emu",
                                MODE_EXPLUS, 13, ACT_EXPLUS),
                        new EmuDef(PKG_RETRO_GAMEBOY,
                                "GBA Emulator: Retro Gameboy (gratuito)",
                                MODE_RETRO_GAMEBOY, 14),
                },
                new Heuristic[]{
                        new Heuristic("myoldboy", MODE_VIEW),
                        new Heuristic("oldboy", MODE_VIEW),
                        new Heuristic("gbc.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("dev.neofodere", MODE_AGBA, ACT_AGBA),
                        new Heuristic("agba", MODE_AGBA, ACT_AGBA),
                        new Heuristic("retro gameboy", MODE_RETRO_GAMEBOY),
                        new Heuristic("gba.game.emulator", MODE_RETRO_GAMEBOY),
                }));

        list.add(new SysDef("GB", "GB", "Game Boy",
                "Nintendo - Game Boy", "gambatte_libretro_android.so",
                "Instale o aGBA (gratuito, port do mGBA: fodsoft.itch.io/agba), o My OldBoy! ou o Pizza Boy GBC (ou o RetroArch com o core Gambatte)",
                s("gb", "dmg"),
                s("gb", "gameboy"),
                new EmuDef[]{
                        new EmuDef(PKG_AGBA, "aGBA (gratuito, mGBA)",
                                MODE_AGBA, 9, ACT_AGBA),
                        new EmuDef("com.fastemulator.gbc", "My OldBoy!",
                                MODE_VIEW, 10),
                        new EmuDef("com.fastemulator.gbcfree",
                                "My OldBoy! Free", MODE_VIEW, 11),
                        new EmuDef("it.dbtecno.pizzaboy", "Pizza Boy GBC",
                                MODE_VIEW, 12),
                        new EmuDef("com.explusalpha.GbcEmu", "GBC.emu",
                                MODE_EXPLUS, 13, ACT_EXPLUS),
                        new EmuDef(PKG_RETRO_GAMEBOY,
                                "GBA Emulator: Retro Gameboy (gratuito)",
                                MODE_RETRO_GAMEBOY, 14),
                },
                new Heuristic[]{
                        new Heuristic("myoldboy", MODE_VIEW),
                        new Heuristic("oldboy", MODE_VIEW),
                        new Heuristic("gbc.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("dev.neofodere", MODE_AGBA, ACT_AGBA),
                        new Heuristic("agba", MODE_AGBA, ACT_AGBA),
                        new Heuristic("retro gameboy", MODE_RETRO_GAMEBOY),
                        new Heuristic("gba.game.emulator", MODE_RETRO_GAMEBOY),
                }));

        list.add(new SysDef("SNES", "SNES", "Super Nintendo (SNES)",
                "Nintendo - Super Nintendo Entertainment System",
                "snes9x_libretro_android.so",
                "Instale o Snes9x EX+ (ou o RetroArch com o core Snes9x)",
                s("sfc", "smc", "fig", "swc"),
                s("snes", "supernintendo", "superfamicom", "sfc"),
                new EmuDef[]{
                        new EmuDef("com.explusalpha.Snes9xPlus", "Snes9x EX+",
                                MODE_EXPLUS, 10, ACT_EXPLUS),
                },
                new Heuristic[]{
                        new Heuristic("snes9x", MODE_EXPLUS, ACT_EXPLUS),
                }));

        list.add(new SysDef("NES", "NES", "NES (Nintendinho)",
                "Nintendo - Nintendo Entertainment System",
                "fceumm_libretro_android.so",
                "Instale o NES.emu (ou o RetroArch com o core FCEUmm)",
                s("nes", "fds", "unf", "unif"),
                s("nes", "famicom", "nintendinho"),
                new EmuDef[]{
                        new EmuDef("com.explusalpha.NesEmu", "NES.emu",
                                MODE_EXPLUS, 10, ACT_EXPLUS),
                },
                new Heuristic[]{
                        new Heuristic("nes.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("nesemu", MODE_VIEW),
                }));

        list.add(new SysDef("N64", "N64", "Nintendo 64",
                "Nintendo - Nintendo 64",
                "mupen64plus_next_libretro_android.so",
                "Recomendado para N64: M64Plus FZ (gratuito, abre o jogo "
                        + "direto pelo M.A.R.K). Alternativa: RetroArch "
                        + "com o core Mupen64Plus-Next",
                s("n64", "z64", "v64"),
                s("n64", "nintendo64"),
                new EmuDef[]{
                        new EmuDef("org.mupen64plusae.v3.fzurita",
                                "M64Plus FZ", MODE_VIEW, 10),
                        new EmuDef("paulscode.android.mupen64plus",
                                "Mupen64Plus AE", MODE_VIEW, 11),
                },
                new Heuristic[]{
                        new Heuristic("mupen64", MODE_VIEW),
                        new Heuristic("m64plus", MODE_VIEW),
                }));

        list.add(new SysDef("GC", "GameCube", "Nintendo GameCube",
                "Nintendo - GameCube", null,
                "Instale o Dolphin",
                s("gcm", "gcz", "tgc", "dol"),
                s("gamecube", "ngc", "gc"),
                new EmuDef[]{
                        new EmuDef("org.dolphinemu.dolphinemu", "Dolphin",
                                MODE_DOLPHIN, 10, ACT_DOLPHIN),
                        new EmuDef("org.dolphinemu.mmjr", "Dolphin MMJR",
                                MODE_DOLPHIN, 11, ACT_DOLPHIN),
                        new EmuDef("org.mm.jr", "Dolphin MMJR2",
                                MODE_DOLPHIN, 12, ACT_DOLPHIN),
                },
                new Heuristic[]{
                        new Heuristic("dolphin", MODE_DOLPHIN, ACT_DOLPHIN),
                }));

        list.add(new SysDef("WII", "Wii", "Nintendo Wii",
                "Nintendo - Wii", null,
                "Instale o Dolphin",
                s("ciso", "wbfs", "wad"),
                s("wii", "nintendowii"),
                new EmuDef[]{
                        new EmuDef("org.dolphinemu.dolphinemu", "Dolphin",
                                MODE_DOLPHIN, 10, ACT_DOLPHIN),
                        new EmuDef("org.dolphinemu.mmjr", "Dolphin MMJR",
                                MODE_DOLPHIN, 11, ACT_DOLPHIN),
                        new EmuDef("org.mm.jr", "Dolphin MMJR2",
                                MODE_DOLPHIN, 12, ACT_DOLPHIN),
                },
                new Heuristic[]{
                        new Heuristic("dolphin", MODE_DOLPHIN, ACT_DOLPHIN),
                }));

        // Nintendo Switch: linhagem Yuzu (Eden e forks). Sem core de
        // RetroArch; abertura por ACTION_VIEW no arquivo, como os
        // frontends chamam. Switch é pesado: no S20 FE só jogo leve,
        // e chaves/firmware são arquivos do próprio usuário — o
        // M.A.R.K nunca fornece nem baixa isso.
        list.add(new SysDef("SWITCH", "Switch", "Nintendo Switch",
                "Nintendo - Nintendo Switch", null,
                "Instale o Eden (Switch é pesado no celular e precisa "
                        + "das chaves/firmware do seu próprio Switch)",
                s("nsp", "xci", "nca", "nro", "xcz", "nsz"),
                s("switch", "nintendoswitch", "nswitch"),
                new EmuDef[]{
                        new EmuDef("dev.eden.eden_emulator", "Eden",
                                MODE_SWITCH, 10,
                                "dev.eden.eden_emulator.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new EmuDef("dev.eden.eden_emulator.nightly",
                                "Eden Nightly", MODE_SWITCH, 11,
                                "dev.eden.eden_emulator.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new EmuDef("dev.edenex.eden_emulator", "Eden Extended",
                                MODE_SWITCH, 12,
                                "dev.eden.eden_emulator.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new EmuDef("dev.legacy.eden_emulator", "Eden Legacy",
                                MODE_SWITCH, 13,
                                "dev.eden.eden_emulator.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new EmuDef("org.sudachi.sudachi_emu", "Sudachi",
                                MODE_SWITCH, 14,
                                "org.sudachi.sudachi_emu.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new EmuDef("org.yuzu.yuzu_emu", "Yuzu",
                                MODE_SWITCH, 15,
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                },
                new Heuristic[]{
                        new Heuristic("eden", MODE_SWITCH,
                                "dev.eden.eden_emulator.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new Heuristic("sudachi", MODE_SWITCH,
                                "org.sudachi.sudachi_emu.ui.main.MainActivity",
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new Heuristic("yuzu", MODE_SWITCH,
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                        new Heuristic("citron", MODE_SWITCH,
                                "org.yuzu.yuzu_emu.ui.main.MainActivity"),
                }));

        list.add(new SysDef("MD", "Mega Drive", "Mega Drive / Genesis",
                "Sega - Mega Drive - Genesis",
                "genesis_plus_gx_libretro_android.so",
                "Instale o MD.emu (ou o RetroArch com o core "
                        + "Genesis Plus GX)",
                s("md", "gen", "smd"),
                s("megadrive", "genesis", "segagenesis", "md"),
                new EmuDef[]{
                        new EmuDef("com.explusalpha.MdEmu", "MD.emu",
                                MODE_EXPLUS, 10, ACT_EXPLUS),
                },
                new Heuristic[]{
                        new Heuristic("md.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("mdemu", MODE_EXPLUS, ACT_EXPLUS),
                }));

        // 32X: nenhum emulador próprio confiável confirmado; a rota é
        // o RetroArch com o core PicoDrive (o MD.emu não roda 32X).
        list.add(new SysDef("32X", "32X", "Sega 32X",
                "Sega - 32X", "picodrive_libretro_android.so",
                "Instale o RetroArch e baixe o core PicoDrive nele",
                s("32x"),
                s("32x", "sega32x"),
                new EmuDef[]{},
                new Heuristic[]{}));

        list.add(new SysDef("SMS", "Master System", "Master System",
                "Sega - Master System - Mark III",
                "genesis_plus_gx_libretro_android.so",
                "Instale o MD.emu (ou o RetroArch com o core "
                        + "Genesis Plus GX)",
                s("sms", "sg"),
                s("mastersystem", "segamastersystem", "sms", "markiii"),
                new EmuDef[]{
                        new EmuDef("com.explusalpha.MdEmu", "MD.emu",
                                MODE_EXPLUS, 10, ACT_EXPLUS),
                },
                new Heuristic[]{
                        new Heuristic("md.emu", MODE_EXPLUS, ACT_EXPLUS),
                        new Heuristic("mdemu", MODE_EXPLUS, ACT_EXPLUS),
                }));

        list.add(new SysDef("SATURN", "Saturn", "Sega Saturn",
                "Sega - Saturn", "yabasanshiro_libretro_android.so",
                "Instale o Yaba Sanshiro 2 (ou o RetroArch com o core "
                        + "YabaSanshiro)",
                s(),
                s("saturn", "segasaturn"),
                new EmuDef[]{
                        new EmuDef("org.devmiyax.yabasanshioro2.pro",
                                "Yaba Sanshiro 2 Pro", MODE_VIEW, 10),
                        new EmuDef("org.devmiyax.yabasanshioro2",
                                "Yaba Sanshiro 2", MODE_VIEW, 11),
                },
                new Heuristic[]{
                        new Heuristic("yabasanshiro", MODE_VIEW),
                        new Heuristic("yabause", MODE_VIEW),
                        new Heuristic("saturn.emu", MODE_EXPLUS, ACT_EXPLUS),
                }));

        list.add(new SysDef("DC", "Dreamcast", "Sega Dreamcast",
                "Sega - Dreamcast", "flycast_libretro_android.so",
                "Instale o Flycast (ou o RetroArch com o core Flycast)",
                s("gdi", "cdi"),
                s("dreamcast", "segadreamcast", "dc"),
                new EmuDef[]{
                        new EmuDef("com.flycast.emulator", "Flycast",
                                MODE_VIEW, 10),
                },
                new Heuristic[]{
                        new Heuristic("flycast", MODE_VIEW),
                        new Heuristic("redream", MODE_VIEW),
                }));

        cache = list;
        return list;
    }

    static SysDef byId(String id) {
        if (id == null) return null;
        for (SysDef def : all()) {
            if (def.id.equals(id)) return def;
        }
        return null;
    }

    /** Nome curto para selo/filtro; sistemas fora do catálogo vão crus. */
    static String displayName(String id) {
        SysDef def = byId(id);
        if (def != null) return def.display;
        if (SYS_UNKNOWN.equals(id)) return "Sem sistema";
        return id == null ? "" : id;
    }

    static String fullName(String id) {
        SysDef def = byId(id);
        return def != null ? def.full : displayName(id);
    }

    // ------------------------------------------------------------ detecção

    /**
     * Extensões compartilhadas por vários sistemas: sozinhas não
     * decidem nada — vale o nome da pasta, a escolha do usuário na
     * hora de escanear, ou perguntar uma vez por pasta.
     */
    private static final Set<String> AMBIGUOUS = new HashSet<String>();
    /** Extensões de disco: só fazem sentido em sistema de disco. */
    private static final Set<String> DISC_EXTS = new HashSet<String>();
    private static final Set<String> DISC_SYSTEMS = new HashSet<String>();
    static {
        String[] ambiguous = {"iso", "bin", "chd", "zip", "7z", "cue", "m3u",
                "gz", "img", "mdf", "nrg", "elf", "pbp", "rvz", "pkg",
                "ccd", "raw"};
        for (String ext : ambiguous) AMBIGUOUS.add(ext);
        String[] disc = {"iso", "chd", "cue", "m3u", "img", "mdf", "nrg",
                "ccd"};
        for (String ext : disc) DISC_EXTS.add(ext);
        String[] discSystems = {"PSP", "PS2", "PS1", "GC", "WII", "SATURN",
                "DC"};
        for (String sys : discSystems) DISC_SYSTEMS.add(sys);
    }

    static boolean isAmbiguousExt(String ext) {
        return AMBIGUOUS.contains(ext);
    }

    /** Todas as extensões que podem ser jogo (para limpar o nome). */
    static boolean isGameExt(String ext) {
        if (AMBIGUOUS.contains(ext)) return true;
        for (SysDef def : all()) {
            for (String unique : def.uniqueExts) {
                if (unique.equals(ext)) return true;
            }
        }
        return false;
    }

    /** Sistema dono de uma extensão única, ou null. */
    static String uniqueSystemForExt(String ext) {
        for (SysDef def : all()) {
            for (String unique : def.uniqueExts) {
                if (unique.equals(ext)) return def.id;
            }
        }
        return null;
    }

    private static String normalizeSegment(String segment) {
        return segment.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }

    /** Pasta de PS3 em algum nível do caminho? */
    static boolean isPs3Path(String path) {
        if (path == null) return false;
        for (String segment : path.split("/")) {
            String n = normalizeSegment(segment);
            if (n.equals("ps3") || n.equals("playstation3")
                    || n.contains("playstation3")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sistema indicado pelo nome das pastas do caminho (da mais
     * profunda para a mais rasa; alias mais longo vence, para
     * "snes" ganhar de "nes" e "gameboycolor" de "gameboy").
     * Alias curto (gb, ds, gc, dc, md, sms) só casa com o segmento
     * inteiro, para não pegar palavra qualquer.
     */
    static String folderSystem(String path) {
        if (path == null) return null;
        String[] segments = path.split("/");
        for (int i = segments.length - 1; i >= 0; i--) {
            String segment = normalizeSegment(segments[i]);
            if (segment.isEmpty()) continue;
            if (segment.startsWith("wiiu")) continue; // Wii U não é Wii
            String best = null;
            int bestLen = 0;
            for (SysDef def : all()) {
                for (String alias : def.folderAliases) {
                    boolean match = alias.length() <= 3
                            ? segment.equals(alias)
                            : segment.contains(alias);
                    if (match && alias.length() > bestLen) {
                        best = def.id;
                        bestLen = alias.length();
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    /** A extensão compartilhada combina com este sistema? */
    private static boolean ambiguousFits(String ext, String system) {
        if ("zip".equals(ext) || "7z".equals(ext)) return true;
        if (DISC_EXTS.contains(ext)) return DISC_SYSTEMS.contains(system);
        if ("raw".equals(ext)) {
            // Faixa de dados de jogo de disco (Dreamcast .gdi etc.):
            // só entra como parte do grupo, nunca como jogo solto.
            return DISC_SYSTEMS.contains(system);
        }
        if ("bin".equals(ext)) {
            return DISC_SYSTEMS.contains(system)
                    || "MD".equals(system) || "32X".equals(system)
                    || "SMS".equals(system);
        }
        if ("gz".equals(ext)) {
            return "PS2".equals(system) || "PSP".equals(system)
                    || "PS1".equals(system);
        }
        if ("elf".equals(ext)) {
            return "PSP".equals(system) || "GC".equals(system)
                    || "WII".equals(system);
        }
        if ("pbp".equals(ext)) {
            return "PSP".equals(system) || "PS1".equals(system);
        }
        if ("rvz".equals(ext)) {
            return "GC".equals(system) || "WII".equals(system);
        }
        if ("pkg".equals(ext)) {
            // .pkg fora de pasta PS3 é pacote de Vita (instalar no Vita3K).
            return "VITA".equals(system);
        }
        return true;
    }

    /**
     * Decide o sistema de um arquivo ao escanear.
     * Retorna: id do sistema, SYS_UNKNOWN (ambíguo sem pista — entra
     * na biblioteca e o usuário confirma uma vez por pasta, ou corrige
     * no menu do jogo), SYS_PS3 (pasta de PS3: não entra, só explica)
     * ou null (não é jogo conhecido).
     *
     * chosenSystem é a escolha explícita do usuário para a pasta
     * ("AUTO" = automático).
     */
    static String detect(String ext, String path, String chosenSystem) {
        if (ext == null || ext.isEmpty()) return null;
        if (isPs3Path(path)) {
            return isGameExt(ext) || "pkg".equals(ext) ? SYS_PS3 : null;
        }
        if (chosenSystem != null && !"AUTO".equals(chosenSystem)) {
            SysDef def = byId(chosenSystem);
            if (def == null) return null;
            for (String unique : def.uniqueExts) {
                if (unique.equals(ext)) return def.id;
            }
            // Escolha explícita: extensão compartilhada vale para ela.
            if ("raw".equals(ext)) {
                return DISC_SYSTEMS.contains(def.id) ? def.id : null;
            }
            if (AMBIGUOUS.contains(ext)) return def.id;
            return null;
        }
        String unique = uniqueSystemForExt(ext);
        if (unique != null) return unique;
        if (!AMBIGUOUS.contains(ext)) return null;
        if ("raw".equals(ext) && folderSystem(path) == null) return null;
        String folder = folderSystem(path);
        if (folder != null) {
            return ambiguousFits(ext, folder) ? folder : null;
        }
        return SYS_UNKNOWN;
    }

    /** Modo padrão ao abrir com um app escolhido manualmente. */
    static String defaultModeForSystem(String system) {
        SysDef def = byId(system);
        if (def != null && def.emulators.length > 0) {
            return def.emulators[0].mode;
        }
        return MODE_VIEW;
    }
}
