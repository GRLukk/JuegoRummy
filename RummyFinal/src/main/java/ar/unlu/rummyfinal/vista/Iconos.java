package ar.unlu.rummyfinal.vista;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.HashMap;
import java.util.Map;

/**
 * Íconos de la vista gráfica: jugador, líder de la sala y empate.
 * Cada imagen se carga una sola vez y se reutiliza. Se usa solo desde el hilo de JavaFX.
 */
final class Iconos {
    private static final String CARPETA = "/ar/unlu/rummyfinal/imagenes/";
    /** Las imágenes originales son muy grandes: se cargan reducidas a este tamaño. */
    private static final double TAMANIO_DE_CARGA = 160;

    private static final Map<String, Image> imagenes = new HashMap<>();

    private Iconos() {
    }

    static ImageView usuario(double tamanio) {
        return icono("imagen_usuario.png", tamanio);
    }

    static ImageView lider(double tamanio) {
        return icono("lider.png", tamanio);
    }

    static ImageView empate(double tamanio) {
        return icono("handshake.png", tamanio);
    }

    private static ImageView icono(String archivo, double tamanio) {
        Image imagen = imagenes.computeIfAbsent(archivo, nombre -> new Image(
                Iconos.class.getResource(CARPETA + nombre).toExternalForm(),
                TAMANIO_DE_CARGA, TAMANIO_DE_CARGA, true, true));
        ImageView vista = new ImageView(imagen);
        vista.setFitWidth(tamanio);
        vista.setFitHeight(tamanio);
        vista.setPreserveRatio(true);
        vista.setSmooth(true);
        return vista;
    }
}
