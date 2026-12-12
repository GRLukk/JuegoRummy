package ar.unlu.rummyfinal.modelo;

import ar.unlu.rummyfinal.serializacion.Serializador;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Partidas ganadas por cada jugador. En disco se guarda un nombre por cada victoria. */
class Ranking {
    private static final int CANTIDAD_EN_EL_TOP = 5;
    private final String archivo;

    Ranking(String archivo) {
        this.archivo = archivo;
    }

    boolean registrarVictoria(String nombre) {
        Serializador serializador = new Serializador(archivo);
        // El primero crea el archivo con su cabecera; los siguientes se agregan sin ella
        return new File(archivo).exists()
                ? serializador.addOneObject(nombre)
                : serializador.writeOneObject(nombre);
    }

    List<PuntajeRanking> getTop() {
        Object[] ganadores = new File(archivo).exists() ? new Serializador(archivo).readObjects() : null;

        Map<String, PuntajeRanking> puntajes = new LinkedHashMap<>();
        if (ganadores != null) {
            for (Object ganador : ganadores) {
                puntajes.computeIfAbsent((String) ganador, PuntajeRanking::new).sumarVictoria();
            }
        }
        List<PuntajeRanking> ordenados = new ArrayList<>(puntajes.values());
        ordenados.sort(Comparator.comparingInt(PuntajeRanking::getVictorias).reversed());
        return new ArrayList<>(ordenados.subList(0, Math.min(CANTIDAD_EN_EL_TOP, ordenados.size())));
    }
}
