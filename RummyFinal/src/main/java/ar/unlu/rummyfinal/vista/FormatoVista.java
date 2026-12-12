package ar.unlu.rummyfinal.vista;

import ar.unlu.rummyfinal.modelo.Carta;
import ar.unlu.rummyfinal.modelo.Evento;
import ar.unlu.rummyfinal.modelo.Jugada;
import ar.unlu.rummyfinal.modelo.Jugador;
import ar.unlu.rummyfinal.modelo.PuntajeRanking;

import java.util.List;

/**
 * Cómo se escriben las cosas del juego en pantalla.
 * Lo comparten las dos vistas para no repetir código.
 */
final class FormatoVista {

    private FormatoVista() {
    }

    static String carta(Carta carta) {
        if (carta.esComodin()) {
            return "[ COMODIN ]";
        }
        String valor = switch (carta.getNum()) {
            case 1 -> "As";
            case 11 -> "J";
            case 12 -> "Q";
            case 13 -> "K";
            default -> String.valueOf(carta.getNum());
        };
        return valor + " de " + carta.getPalo().name();
    }

    static String jugada(Jugada jugada) {
        StringBuilder sb = new StringBuilder("Jugada [");
        String separador = "";
        for (Carta c : jugada.getCartas()) {
            sb.append(separador).append(carta(c));
            separador = ", ";
        }
        return sb.append("]").toString();
    }

    static String mano(List<Carta> mano) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mano.size(); i++) {
            sb.append(String.format("  %2d.  %s%n", i + 1, carta(mano.get(i))));
        }
        return sb.toString();
    }

    static String mesa(List<Jugador> jugadores) {
        StringBuilder sb = new StringBuilder("--- JUGADAS BAJADAS (Mesa) ---\n");
        for (Jugador j : jugadores) {
            if (!j.getJugadasBajadas().isEmpty()) {
                sb.append("  Jugador: ").append(j.getNombre()).append("\n");
                for (Jugada jugada : j.getJugadasBajadas()) {
                    sb.append("    - ").append(jugada(jugada)).append("\n");
                }
            }
        }
        return sb.toString();
    }

    static String lobby(List<Jugador> jugadores, int miIndice, List<String> nombresEsperados,
                        List<PuntajeRanking> ranking) {
        StringBuilder sb = new StringBuilder("--- SALA DE ESPERA (LOBBY) ---\n\n");
        for (int i = 0; i < jugadores.size(); i++) {
            Jugador j = jugadores.get(i);
            String rol = j.isLider() ? " ★ (Líder)" : "";
            String estado = j.isListo() ? "[LISTO]" : "[ESPERANDO]";
            String tu = (i == miIndice) ? " <- TÚ" : "";
            sb.append(String.format("%d. %s%s  %s%s%n", i + 1, j.getNombre(), rol, estado, tu));
        }
        return sb.append("\n").append(resumenSala(jugadores, nombresEsperados, ranking)).toString();
    }

    /** La parte de la sala que no es la lista de jugadores: cuántos están listos y el ranking. */
    static String resumenSala(List<Jugador> jugadores, List<String> nombresEsperados,
                              List<PuntajeRanking> ranking) {
        StringBuilder sb = new StringBuilder();
        long listos = jugadores.stream().filter(Jugador::isListo).count();
        sb.append("Listos: ").append(listos).append("/").append(jugadores.size());
        if (nombresEsperados.isEmpty()) {
            sb.append(" (mínimo 2 para iniciar)");
        } else {
            sb.append("\nSe retoma la partida guardada de: ").append(String.join(", ", nombresEsperados));
        }
        return sb.append("\n\n").append(ranking(ranking)).toString();
    }

    static String ranking(List<PuntajeRanking> ranking) {
        StringBuilder sb = new StringBuilder("--- RANKING TOP 5 (partidas ganadas) ---\n");
        if (ranking.isEmpty()) {
            sb.append("  Todavía no hay partidas terminadas.\n");
        }
        for (int i = 0; i < ranking.size(); i++) {
            PuntajeRanking p = ranking.get(i);
            sb.append(String.format("  %d. %-15s %d%n", i + 1, p.getNombre(), p.getVictorias()));
        }
        return sb.toString();
    }

    static String puntajes(List<Jugador> jugadores) {
        StringBuilder sb = new StringBuilder();
        for (Jugador j : jugadores) {
            sb.append(String.format("%-15s %d puntos%n", j.getNombre(), j.getPuntajeAcumulado()));
        }
        return sb.toString();
    }

    static String jugadaAjena(String nombre, Evento evento) {
        String accion = switch (evento) {
            case CARTA_ROBADA -> "robó una carta.";
            case CARTA_DESCARTADA -> "descartó una carta.";
            default -> "bajó o enganchó una jugada en la mesa.";
        };
        return ">>> " + nombre + " " + accion;
    }

    static boolean nombreValido(String nombre) {
        return nombre.matches("^[a-zA-Z0-9]{1,15}$");
    }
}
