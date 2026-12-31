package com.danilo.starkgamehub;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agrupamento de jogos divididos em arquivos (Mark 33).
 *
 * Um jogo de Dreamcast costuma vir como .gdi + faixas .bin/.raw, ou
 * em vários discos/partes (.cdi Disc 1/2/3). No Redream isso é um
 * jogo só; aqui também: a biblioteca guarda todos os arquivos, mas a
 * grade mostra uma capa só e abre a entrada certa (.gdi/.cue/disco 1).
 * A mesma regra serve para multi-disco/faixas dos outros sistemas de
 * disco. Nada é apagado do aparelho — é só agrupamento de exibição.
 *
 * Classe pura (sem Android) para poder testar fora do aparelho.
 */
final class GameGrouping {

    private GameGrouping() {
    }

    /** Resultado da leitura de um nome de arquivo. */
    static final class Part {
        String baseKey = "";     // título normalizado sem disco/parte/faixa
        String displayBase = ""; // título legível sem disco/parte/faixa
        String ext = "";
        int disc = 0;            // 0 = sem número de disco/parte
        int track = 0;           // 0 = não é faixa
        boolean trackFile = false;
        boolean launchable = true;
    }

    private static final Pattern DISC_PAREN = Pattern.compile(
            "(?i)[\\(\\[]\\s*(?:disc|disk|cd|part|parte|disco)\\s*[-_ ]?\\s*"
                    + "(\\d{1,2}|[a-d])\\s*(?:of|de|/)\\s*\\d{1,2}\\s*[\\)\\]]");
    private static final Pattern DISC_PAREN_SIMPLE = Pattern.compile(
            "(?i)[\\(\\[]\\s*(?:disc|disk|cd|part|parte|disco)\\s*[-_ ]?\\s*"
                    + "(\\d{1,2}|[a-d])\\s*[\\)\\]]");
    private static final Pattern DISC_SUFFIX = Pattern.compile(
            "(?i)(?:^|[\\s._\\-]+)(?:disc|disk|cd|part|parte|disco)"
                    + "\\s*[-_ ]?\\s*(\\d{1,2}|[a-d])\\s*$");
    private static final Pattern DISC_GLUED = Pattern.compile(
            "(?i)(?:^|[\\s._\\-])(?:cd|disc|disk)(\\d{1,2})\\s*$");
    private static final Pattern TRACK_PAREN = Pattern.compile(
            "(?i)[\\(\\[]\\s*(?:track|trk|faixa)\\s*[-_ ]?\\s*(\\d{1,3})\\s*[\\)\\]]");
    private static final Pattern TRACK_SUFFIX = Pattern.compile(
            "(?i)(?:^|[\\s._\\-])(?:track|trk|faixa)\\s*[-_ ]?\\s*(\\d{1,3})\\s*$");
    private static final Pattern TRACK_ONLY = Pattern.compile(
            "(?i)^(?:track|trk|faixa)\\s*[-_ ]?\\s*(\\d{1,3})$");

    /** Extensões que são faixa de dados, não entrada do jogo. */
    static boolean isTrackExt(String ext) {
        return "raw".equals(ext);
    }

    /** Extensões de entrada preferidas ao abrir o grupo. */
    static int launchPriority(String ext) {
        if ("m3u".equals(ext)) return 0;
        if ("gdi".equals(ext)) return 1;
        if ("cue".equals(ext)) return 2;
        if ("cdi".equals(ext)) return 3;
        if ("chd".equals(ext)) return 4;
        if ("iso".equals(ext)) return 5;
        if ("rvz".equals(ext) || "wbfs".equals(ext)) return 6;
        if ("bin".equals(ext) || "img".equals(ext)) return 8;
        if ("raw".equals(ext)) return 20;
        return 7;
    }

    static String extensionOf(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    static String stripExtension(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static int numberOf(String token) {
        if (token == null || token.isEmpty()) return 0;
        char c = Character.toLowerCase(token.charAt(0));
        if (token.length() == 1 && c >= 'a' && c <= 'd') return c - 'a' + 1;
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Lê um nome de arquivo (com extensão) e separa título, disco e
     * faixa. Exemplos:
     *  "Shenmue (Disc 1) (Track 01).bin" -> base Shenmue, disco 1, faixa 1
     *  "Sonic Adventure 2 (USA) (Disc 2).cdi" -> disco 2
     *  "track03.raw" -> só faixa, sem título próprio
     *  "Final Fantasy VII CD2.bin" -> disco 2
     */
    static Part parse(String fileName) {
        Part part = new Part();
        String name = fileName == null ? "" : fileName.trim();
        part.ext = extensionOf(name);
        String base = stripExtension(name).replace('_', ' ').trim();

        Matcher only = TRACK_ONLY.matcher(base);
        if (only.matches()) {
            part.track = numberOf(only.group(1));
            part.trackFile = true;
            part.launchable = false;
            part.baseKey = "";
            part.displayBase = "";
            return part;
        }

        String work = base;
        Matcher track = TRACK_PAREN.matcher(work);
        if (track.find()) {
            part.track = numberOf(track.group(1));
            work = (work.substring(0, track.start()) + " "
                    + work.substring(track.end())).trim();
        } else {
            Matcher suffix = TRACK_SUFFIX.matcher(work);
            if (suffix.find() && suffix.start() > 0) {
                part.track = numberOf(suffix.group(1));
                work = work.substring(0, suffix.start()).trim();
            }
        }

        Matcher disc = DISC_PAREN.matcher(work);
        boolean discFound = disc.find();
        if (!discFound) {
            disc = DISC_PAREN_SIMPLE.matcher(work);
            discFound = disc.find();
        }
        if (discFound) {
            part.disc = numberOf(disc.group(1));
            work = (work.substring(0, disc.start()) + " "
                    + work.substring(disc.end())).trim();
        } else {
            Matcher suffix = DISC_SUFFIX.matcher(work);
            if (suffix.find() && suffix.start() > 0) {
                part.disc = numberOf(suffix.group(1));
                work = work.substring(0, suffix.start()).trim();
            } else {
                Matcher glued = DISC_GLUED.matcher(work);
                if (glued.find() && glued.start() > 0) {
                    part.disc = numberOf(glued.group(1));
                    work = work.substring(0, glued.start()).trim();
                }
            }
        }

        work = work.replaceAll("\\s+", " ")
                .replaceAll("[\\s._\\-]+$", "").trim();
        part.displayBase = work.isEmpty() ? base : work;
        part.baseKey = normalizeKey(work);

        // Faixa: tem número de faixa, ou é .raw, ou é .bin/.img que
        // acompanha um .gdi/.cue (decidido pelo grupo, não aqui).
        part.trackFile = part.track > 0 || isTrackExt(part.ext);
        part.launchable = !part.trackFile;
        return part;
    }

    /** Chave comparável: sem acento, região/tags, pontuação. */
    static String normalizeKey(String name) {
        if (name == null) return "";
        String n = name.replaceAll("\\[[^\\]]*\\]", " ");
        n = n.replaceAll("\\([^)]*\\)", " ");
        n = Normalizer.normalize(n, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT).replace("&", " and ")
                .replace("'", "");
        n = n.replaceAll("[^a-z0-9]+", " ").trim()
                .replaceAll("\\s+", " ");
        if (n.startsWith("the ")) n = n.substring(4);
        if (n.endsWith(" the")) n = n.substring(0, n.length() - 4);
        return n;
    }

    /**
     * Chave do grupo: sistema + pasta + título sem disco/parte/faixa.
     * Arquivo só de faixa (track01.bin) não tem título: usa a pasta,
     * para cair no grupo do .gdi/.cue da mesma pasta.
     */
    static String groupKey(String system, String folder, Part part) {
        String sys = system == null ? "" : system;
        String dir = folder == null ? "" : folder.toLowerCase(Locale.ROOT);
        if (part.baseKey.isEmpty()) return sys + "|" + dir + "|*tracks*";
        return sys + "|" + dir + "|" + part.baseKey;
    }

    /** Rótulo do disco/parte para o menu de escolha. */
    static String discLabel(Part part, String fileName) {
        if (part.disc > 0) return "Disco " + part.disc;
        return fileName == null ? "Jogo" : stripExtension(fileName);
    }
}
