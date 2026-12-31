package com.danilo.starkgamehub;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Regras puras da abertura no Retro Gameboy e no aGBA.
 *
 * Nenhum dos dois expõe hoje uma rota direta utilizável por outro
 * app para abrir a ROM (o VIEW do Mark 26 só caía na tela inicial
 * do Retro Gameboy; a activity de jogo do aGBA não é exportada),
 * então o M.A.R.K procura o jogo já importado na biblioteca dele
 * e toca nele. Esta classe só decide texto: o que parece ser o jogo, o que
 * é botão de jogar e o que a automação nunca pode tocar. Fica fora
 * do serviço de acessibilidade para poder ser testada sem aparelho.
 */
final class RetroGameboyPolicy {

    private RetroGameboyPolicy() {
    }

    /** Minúsculas, sem acentos/pontuação, espaços simples. */
    static String normalize(String raw) {
        if (raw == null) return "";
        String n = raw.replace("…", " ").replace("...", " ");
        n = Normalizer.normalize(n, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT);
        n = n.replace("&", " and ").replace("'", "");
        n = n.replaceAll("[^a-z0-9]+", " ").trim()
                .replaceAll("\\s+", " ");
        return n;
    }

    /**
     * Nome comparável do jogo: sem extensão, sem região/revisão entre
     * parênteses ou colchetes, sem underscores e sem marcadores de
     * dump. "Pokemon - FireRed Version (USA).gba" vira
     * "pokemon firered version".
     */
    static String cleanTitle(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        // Nome do arquivo a partir de caminho/URI, se vier assim.
        int slash = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (slash >= 0 && slash + 1 < s.length()) {
            s = s.substring(slash + 1);
        }
        s = s.replaceAll("(?i)\\.(gba|gbc|gb|agb|cgb|dmg|zip|7z)$", "");
        s = s.replaceAll("\\([^)]*\\)", " ");
        s = s.replaceAll("\\[[^\\]]*\\]", " ");
        String n = normalize(s);
        StringBuilder out = new StringBuilder();
        for (String token : n.split(" ")) {
            if (token.isEmpty() || isDumpToken(token)) continue;
            if (out.length() > 0) out.append(' ');
            out.append(token);
        }
        return out.toString();
    }

    private static boolean isDumpToken(String token) {
        String[] dump = {"usa", "europe", "eur", "japan", "jpn", "world",
                "brazil", "bra", "portugal", "rev", "revision", "beta",
                "proto", "prototype", "demo", "unl", "homebrew", "v1",
                "v2", "v3", "v10", "v11", "v12", "v20", "en", "pt",
                "ptbr", "gba", "gbc", "gb", "rom", "dump", "patched",
                "hack", "translation", "traduzido", "traducao"};
        for (String d : dump) {
            if (token.equals(d)) return true;
        }
        return false;
    }

    /**
     * Pontua um texto da tela do emulador como sendo o jogo pedido.
     * 0 = não tocar. Só casamento forte passa do corte usado pelo
     * serviço, para não abrir o jogo errado da biblioteca.
     */
    static int gameScore(String candidateRaw, String titleRaw,
                         String fileRaw) {
        String candidate = cleanTitle(candidateRaw);
        if (candidate.isEmpty() || isForbiddenAction(candidate)
                || isPlayLabel(candidate) || isLibraryTab(candidate)
                || isScanLabel(candidate) || isSearchLabel(candidate)) {
            return 0;
        }
        int best = scoreAgainst(candidate, cleanTitle(titleRaw));
        best = Math.max(best, scoreAgainst(candidate, cleanTitle(fileRaw)));
        return best;
    }

    private static int scoreAgainst(String candidate, String wanted) {
        if (candidate.isEmpty() || wanted.isEmpty()) return 0;
        if (candidate.equals(wanted)) return 100;
        if (candidate.contains(wanted)) return 94;
        if (wanted.contains(candidate) && candidate.length() >= 8) {
            return 88;
        }
        String[] tokens = significantTokens(wanted);
        if (tokens.length == 0) return 0;
        if (tokens.length >= 2
                && candidate.contains(tokens[0] + " " + tokens[1])) {
            // Frase inicial igual, mas exige mais um token quando o
            // título é longo (ex.: Pokemon FireRed x LeafGreen).
            if (tokens.length == 2) return 90;
            int matched = countMatched(candidate, tokens);
            if (matched >= tokens.length - 1) return 90;
            return 0;
        }
        int matched = countMatched(candidate, tokens);
        if (matched == tokens.length && tokens.length >= 2) return 86;
        if (tokens.length == 1 && tokens[0].length() >= 5
                && candidate.startsWith(tokens[0])) return 86;
        return 0;
    }

    private static int countMatched(String candidate, String[] tokens) {
        String[] present = candidate.split(" ");
        int matched = 0;
        for (String token : tokens) {
            for (String p : present) {
                if (p.equals(token)
                        || (p.length() >= 5 && token.startsWith(p))) {
                    matched++;
                    break;
                }
            }
        }
        return matched;
    }

    private static String[] significantTokens(String normalized) {
        List<String> out = new ArrayList<String>();
        for (String token : normalized.split(" ")) {
            if (token.length() <= 2) continue;
            if (token.equals("version") || token.equals("versao")
                    || token.equals("edition") || token.equals("edicao")) {
                continue;
            }
            out.add(token);
        }
        return out.toArray(new String[0]);
    }

    /**
     * Consulta para busca que filtra por substring do título
     * (aGBA: title.contains(query)). O título limpo inteiro pode
     * não ser substring ("pokemon firered" não está em
     * "Pokemon - FireRed Version (USA)"), então usa o token
     * distintivo mais longo do título/arquivo.
     */
    static String searchQuery(String titleRaw, String fileRaw) {
        String[] queries = searchQueries(titleRaw, fileRaw);
        return queries.length > 0 ? queries[0] : "";
    }

    /**
     * Consultas em sequência para busca por substring. Remove
     * dígitos finais grudados numa palavra ("emerald4" vira
     * "emerald", que é substring de "Pokemon - Emerald Version"),
     * prefere o token distintivo mais longo e mantém os demais
     * como reserva se a primeira consulta não achar nada.
     */
    static String[] searchQueries(String titleRaw, String fileRaw) {
        List<String> tokens = new ArrayList<String>();
        addSearchTokens(tokens, cleanTitle(titleRaw));
        addSearchTokens(tokens, cleanTitle(fileRaw));
        // Mais longo primeiro (mais distintivo); empate mantém a
        // ordem do título. Ordenação estável simples.
        for (int i = 1; i < tokens.size(); i++) {
            String value = tokens.get(i);
            int j = i - 1;
            while (j >= 0
                    && tokens.get(j).length() < value.length()) {
                tokens.set(j + 1, tokens.get(j));
                j--;
            }
            tokens.set(j + 1, value);
        }
        List<String> out = new ArrayList<String>();
        for (String token : tokens) {
            if (token.length() >= 4 && !out.contains(token)) {
                out.add(token);
            }
        }
        if (out.isEmpty()) {
            String clean = cleanTitle(titleRaw);
            if (clean.isEmpty()) clean = cleanTitle(fileRaw);
            if (!clean.isEmpty()) out.add(clean);
        }
        return out.toArray(new String[0]);
    }

    private static void addSearchTokens(List<String> out,
                                        String clean) {
        for (String token : significantTokens(clean)) {
            String fixed = stripGluedTrailingDigits(token);
            if (!fixed.isEmpty() && !out.contains(fixed)) {
                out.add(fixed);
            }
        }
    }

    /**
     * "emerald4" -> "emerald"; "sonic2" -> "sonic". Só quando a
     * parte de letras continua longa o bastante para ser substring
     * distintiva; números puros e códigos curtos ficam intactos.
     */
    static String stripGluedTrailingDigits(String token) {
        if (token == null) return "";
        int end = token.length();
        while (end > 0
                && Character.isDigit(token.charAt(end - 1))) {
            end--;
        }
        if (end == token.length() || end < 4) return token;
        String letters = token.substring(0, end);
        for (int i = 0; i < letters.length(); i++) {
            if (!Character.isLetter(letters.charAt(i))) {
                return token;
            }
        }
        return letters;
    }

    /** Tela de jogo do emulador (aGBA: EmulatorActivity). */
    static boolean isEmulatorGameActivity(String className) {
        if (className == null) return false;
        String c = className.toLowerCase(Locale.ROOT);
        return c.contains("emulatoractivity")
                || c.contains("gameactivity")
                || c.contains("gameplayactivity");
    }

    /**
     * Texto que só aparece na biblioteca do emulador, não no jogo:
     * abas de plataforma e busca de jogos do aGBA/Retro Gameboy.
     */
    static boolean isEmulatorLibraryMarker(String normalized) {
        if (normalized == null) return false;
        String[] markers = {"all platforms", "todas as plataformas",
                "search games", "buscar jogos", "no games found",
                "added games", "jogos adicionados", "my games",
                "meus jogos"};
        for (String marker : markers) {
            if (normalized.equals(marker)) return true;
        }
        return false;
    }

    /** Botão claro de começar/continuar o jogo já aberto na tela. */
    static boolean isPlayLabel(String normalized) {
        if (normalized == null || normalized.isEmpty()
                || normalized.length() > 32) return false;
        if (isForbiddenAction(normalized)) return false;
        String[] labels = {"play", "jogar", "play now", "jogar agora",
                "resume", "continue", "continuar", "continuar jogando",
                "start", "iniciar", "start game", "iniciar jogo",
                "launch", "launch game", "abrir jogo"};
        for (String label : labels) {
            if (normalized.equals(label)) return true;
        }
        return false;
    }

    /** Aba da biblioteca dele onde o jogo importado deve estar. */
    static boolean isLibraryTab(String normalized) {
        if (normalized == null) return false;
        String[] labels = {"added games", "jogos adicionados",
                "my games", "meus jogos", "library", "biblioteca",
                "all games", "todos os jogos", "recently played",
                "jogados recentemente", "favorites", "favoritos",
                "home", "inicio"};
        for (String label : labels) {
            if (normalized.equals(label)) return true;
        }
        return false;
    }

    /** Rótulo de importar/escanear: jogo ainda não está na biblioteca. */
    static boolean isScanLabel(String normalized) {
        if (normalized == null) return false;
        String[] labels = {"scan games", "scan", "escanear jogos",
                "escanear", "import games", "importar jogos",
                "add games", "adicionar jogos", "scan now",
                "escanear agora", "rescan", "no games found",
                "open settings", "volver a escanear",
                "no se han encontrado juegos", "abrir ajustes",
                "reanalyser", "aucun jeu trouve",
                "ouvrir les parametres"};
        for (String label : labels) {
            if (normalized.equals(label)) return true;
        }
        return false;
    }

    static boolean isSearchLabel(String normalized) {
        if (normalized == null) return false;
        String[] labels = {"search", "buscar", "pesquisar", "procurar",
                "search games", "buscar jogos", "search game",
                "buscar jogo", "buscar juegos", "rechercher un jeu",
                "rechercher"};
        for (String label : labels) {
            if (normalized.equals(label)) return true;
        }
        return false;
    }

    /**
     * Nunca tocar: anúncio, compra, assinatura/premium, login,
     * configurações e afins. Vale para o rótulo inteiro ou para o
     * termo como palavra dentro dele.
     */
    static boolean isForbiddenAction(String normalized) {
        if (normalized == null || normalized.isEmpty()) return false;
        String[] bad = {"premium", "assinatura", "subscribe",
                "subscription", "assinar", "comprar", "compra", "buy",
                "purchase", "preco", "price", "pagamento", "payment",
                "anuncio", "advertisement", "ads", "remove ads",
                "remover anuncios", "upgrade", "trial", "teste gratis",
                "free trial", "login", "sign in", "entrar na conta",
                "fazer login", "configuracoes", "settings", "perfil",
                "profile", "sair da conta", "logout", "excluir",
                "delete", "senha", "password", "carteira", "wallet",
                "download", "baixar", "instalar", "install", "pro",
                "vip", "oferta", "offer", "desconto", "discount"};
        for (String term : bad) {
            if (normalized.equals(term)
                    || normalized.startsWith(term + " ")
                    || normalized.endsWith(" " + term)
                    || normalized.contains(" " + term + " ")) {
                return true;
            }
        }
        return false;
    }
}
