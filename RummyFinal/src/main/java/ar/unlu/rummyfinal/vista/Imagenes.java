package ar.unlu.rummyfinal.vista;

import ar.unlu.rummyfinal.modelo.Carta;
import ar.unlu.rummyfinal.modelo.Palo;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.HashMap;
import java.util.Map;

/**
 * Las imágenes de la vista gráfica: las cartas del modelo (imagenes/Cartas) y los íconos.
 * Cada imagen se carga una sola vez y se reutiliza. Se usa solo desde el hilo de JavaFX.
 */
final class Imagenes {
    private static final String CARPETA = "/ar/unlu/rummyfinal/imagenes/";
    /** Alto / ancho de una carta (las imágenes miden 500 x 726). */
    static final double PROPORCION = 1.452;
    /** Se cargan reducidas: alcanza para que se vean nítidas y ocupan mucha menos memoria. */
    private static final double ANCHO_DE_CARGA = 200;
    private static final double ANCHO_DE_CARGA_ICONO = 160;

    private static final Map<String, Image> imagenes = new HashMap<>();

    private Imagenes() {
    }

    static ImageView frente(Carta carta, double ancho) {
        return frente(carta.getNum(), carta.getPalo(), ancho);
    }

    /** Para dibujar una carta que no está en juego (por ejemplo, en las reglas). */
    static ImageView frente(int numero, Palo palo, double ancho) {
        return dibujo(nombreDeArchivo(numero, palo), ancho);
    }

    static ImageView dorso(double ancho) {
        return dibujo("card_back_red", ancho);
    }

    //----- ÍCONOS -----
    static ImageView usuario(double tamanio) {
        return icono("imagen_usuario", tamanio);
    }

    static ImageView lider(double tamanio) {
        return icono("lider", tamanio);
    }

    static ImageView empate(double tamanio) {
        return icono("handshake", tamanio);
    }

    private static ImageView icono(String archivo, double tamanio) {
        ImageView icono = new ImageView(imagen(archivo, ANCHO_DE_CARGA_ICONO));
        icono.setFitWidth(tamanio);
        icono.setFitHeight(tamanio);
        icono.setPreserveRatio(true);
        icono.setSmooth(true);
        return icono;
    }

    private static ImageView dibujo(String archivo, double ancho) {
        ImageView dibujo = new ImageView(imagen("Cartas/" + archivo, ANCHO_DE_CARGA));
        dibujo.setFitWidth(ancho);
        dibujo.setFitHeight(ancho * PROPORCION);
        dibujo.setSmooth(true);
        dibujo.setEffect(EstilosTablero.sombraCarta());
        return dibujo;
    }

    private static Image imagen(String archivo, double anchoDeCarga) {
        return imagenes.computeIfAbsent(archivo, nombre -> new Image(
                Imagenes.class.getResource(CARPETA + nombre + ".png").toExternalForm(),
                anchoDeCarga, 0, true, true));
    }

    /** Ejemplo: el 7 de DIAMANTE es "7_of_diamonds". */
    private static String nombreDeArchivo(int numero, Palo palo) {
        if (palo == Palo.COMODIN) {
            return "black_joker";
        }
        String valor = switch (numero) {
            case 1 -> "ace";
            case 11 -> "jack";
            case 12 -> "queen";
            case 13 -> "king";
            default -> String.valueOf(numero);
        };
        String nombrePalo = switch (palo) {
            case PICA -> "spades";
            case TREBOL -> "clubs";
            case CORAZON -> "hearts";
            case DIAMANTE -> "diamonds";
            case COMODIN -> "joker";
        };
        return valor + "_of_" + nombrePalo;
    }
}
