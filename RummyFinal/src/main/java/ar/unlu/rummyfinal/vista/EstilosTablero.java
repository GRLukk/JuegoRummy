package ar.unlu.rummyfinal.vista;

import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/**
 * Aspecto del tablero de la vista gráfica: colores, sombras y fondos.
 * Está separado para que VistaGrafica se ocupe solo de qué mostrar y no de cómo se ve.
 */
final class EstilosTablero {

    private static final String TAPETE = "/ar/unlu/rummyfinal/imagenes/Tapete.png";
    private static final Color DORADO = Color.web("#ffd54f");

    static final String FUENTE = "-fx-font-family: 'Segoe UI', 'Arial';";

    /** Cartel de cada jugador: ícono, nombre y puntos (dorado si es su turno). */
    static final String CARTEL_JUGADOR = "-fx-background-color: rgba(0, 0, 0, 0.5); -fx-background-radius: 14;"
            + "-fx-padding: 3 12 3 5;";
    static final String CARTEL_EN_TURNO = CARTEL_JUGADOR
            + "-fx-background-color: linear-gradient(to bottom, #f3d27a, #b8892c);";
    static final String NOMBRE_JUGADOR = "-fx-text-fill: white; -fx-font-size: 13; -fx-font-weight: bold;";
    static final String NOMBRE_EN_TURNO = NOMBRE_JUGADOR + "-fx-text-fill: #1e1606;";

    /** Filas de la sala de espera. */
    static final String FILA_SALA = "-fx-background-color: rgba(255, 255, 255, 0.07); -fx-background-radius: 10;"
            + "-fx-padding: 5 14 5 8;";
    static final String NOMBRE_SALA = "-fx-text-fill: white; -fx-font-size: 15; -fx-font-weight: bold;";
    static final String SALA_LISTO = "-fx-text-fill: #9be37f; -fx-font-size: 12; -fx-font-weight: bold;";
    static final String SALA_ESPERANDO = "-fx-text-fill: #ecd9a0; -fx-font-size: 12; -fx-font-weight: bold;";

    /** Oscurece el tablero detrás de la propuesta de empate. */
    static final String CAPA_OSCURA = "-fx-background-color: rgba(0, 0, 0, 0.55);";

    static final String ROTULO = "-fx-text-fill: #ecd9a0; -fx-font-size: 11; -fx-font-weight: bold;";
    static final String CONTADOR = "-fx-text-fill: white; -fx-font-size: 13; -fx-font-weight: bold;"
            + "-fx-background-color: rgba(0, 0, 0, 0.7); -fx-background-radius: 10; -fx-padding: 1 8 1 8;";
    static final String ESTADO = "-fx-text-fill: white; -fx-font-size: 19; -fx-font-weight: bold;"
            + "-fx-effect: dropshadow(gaussian, black, 4, 0.5, 0, 1);";

    static final String MESA = "-fx-background: transparent; -fx-background-color: transparent;"
            + "-fx-base: #24452c;";
    static final String JUGADA = "-fx-background-color: rgba(0, 0, 0, 0.2); -fx-background-radius: 8;"
            + "-fx-padding: 6 8 4 8;";
    static final String JUGADA_ELEGIBLE = JUGADA
            + "-fx-border-color: #ffd54f; -fx-border-radius: 8;";
    static final String JUGADA_ELEGIBLE_RESALTADA = JUGADA_ELEGIBLE
            + "-fx-background-color: rgba(255, 213, 79, 0.3);";
    static final String DUENIO_JUGADA = "-fx-text-fill: #ecd9a0; -fx-font-size: 10;";

    static final String LOG = "-fx-background: rgba(0, 0, 0, 0.45); -fx-background-color: transparent;"
            + "-fx-base: #24452c;";
    static final String TEXTO_LOG = "-fx-text-fill: #f1f1f1; -fx-font-size: 11; -fx-padding: 3 8 3 8;";
    static final String AVISO = "-fx-text-fill: white; -fx-font-size: 15; -fx-font-weight: bold;"
            + "-fx-background-color: rgba(150, 30, 30, 0.92); -fx-background-radius: 10; -fx-padding: 8 18 8 18;";

    static final String PANEL = "-fx-background-color: rgba(8, 22, 14, 0.9); -fx-background-radius: 14;"
            + "-fx-border-color: #c9a24a; -fx-border-width: 2; -fx-border-radius: 14; -fx-padding: 24 40 24 40;";
    static final String PANEL_TITULO = "-fx-text-fill: #e9c46a; -fx-font-family: 'Georgia';"
            + "-fx-font-size: 24; -fx-font-weight: bold;";
    static final String PANEL_TEXTO = "-fx-text-fill: #eeeeee; -fx-font-family: 'Consolas', 'Courier New', monospace;"
            + "-fx-font-size: 13;";

    private static final String BOTON = "-fx-background-radius: 7; -fx-border-radius: 7; -fx-text-fill: white;"
            + "-fx-font-size: 13; -fx-font-weight: bold; -fx-padding: 8 16 8 16;";
    private static final String BOTON_PRINCIPAL = BOTON + "-fx-border-color: #f0b56a;"
            + "-fx-background-color: linear-gradient(to bottom, #d9822b, #8a4a12);";
    private static final String BOTON_PRINCIPAL_RESALTADO = BOTON + "-fx-border-color: #f0b56a;"
            + "-fx-background-color: linear-gradient(to bottom, #eb9a45, #9c5718);";
    private static final String BOTON_SECUNDARIO = BOTON + "-fx-border-color: #90a4ae;"
            + "-fx-background-color: linear-gradient(to bottom, #4b5a60, #263238);";
    private static final String BOTON_SECUNDARIO_RESALTADO = BOTON + "-fx-border-color: #90a4ae;"
            + "-fx-background-color: linear-gradient(to bottom, #5f7078, #37474f);";

    private EstilosTablero() {
    }

    /** Pone el tapete de fondo, estirado para ocupar toda la región. */
    static void ponerTapete(Region region) {
        Image tapete = new Image(EstilosTablero.class.getResource(TAPETE).toExternalForm());
        // En porcentaje, 1 = 100 %: la imagen ocupa todo el ancho y todo el alto
        BackgroundSize todoElEspacio = new BackgroundSize(1, 1, true, true, false, false);
        region.setBackground(new Background(new BackgroundImage(tapete, BackgroundRepeat.NO_REPEAT,
                BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER, todoElEspacio)));
    }

    /** Botón naranja (o gris si es secundario) que se aclara al pasar el mouse. */
    static void darEstiloBoton(Button boton, boolean secundario) {
        String normal = secundario ? BOTON_SECUNDARIO : BOTON_PRINCIPAL;
        String resaltado = secundario ? BOTON_SECUNDARIO_RESALTADO : BOTON_PRINCIPAL_RESALTADO;
        boton.setStyle(normal);
        boton.setCursor(Cursor.HAND);
        boton.hoverProperty().addListener((propiedad, antes, mouseEncima) ->
                boton.setStyle(mouseEncima ? resaltado : normal));
    }

    /** Botón que es solo una imagen: brilla y crece un poco al pasar el mouse. */
    static void darEstiloBotonIcono(Button boton) {
        boton.setStyle("-fx-background-color: transparent; -fx-padding: 0;");
        boton.setCursor(Cursor.HAND);
        boton.hoverProperty().addListener((propiedad, antes, mouseEncima) -> {
            boton.setEffect(mouseEncima ? brilloDorado() : sombraCarta());
            boton.setScaleX(mouseEncima ? 1.08 : 1);
            boton.setScaleY(mouseEncima ? 1.08 : 1);
        });
        boton.setEffect(sombraCarta());
    }

    /** Lugar vacío del pozo: un rectángulo punteado. */
    static Region pozoVacio(double ancho, double alto) {
        Region vacio = new Region();
        vacio.setPrefSize(ancho, alto);
        vacio.setBorder(new Border(new BorderStroke(Color.rgb(255, 255, 255, 0.55),
                BorderStrokeStyle.DASHED, new CornerRadii(6), new BorderWidths(2))));
        return vacio;
    }

    /** Sombra normal de una carta sobre el paño. */
    static DropShadow sombraCarta() {
        return new DropShadow(BlurType.GAUSSIAN, Color.rgb(0, 0, 0, 0.55), 6, 0.2, 1, 2);
    }

    /** Brillo de lo que se puede tocar o de lo que está elegido. */
    static DropShadow brilloDorado() {
        return new DropShadow(BlurType.GAUSSIAN, DORADO, 18, 0.6, 0, 0);
    }
}
