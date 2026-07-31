package ar.unlu.rummyfinal.controller;

import ar.edu.unlu.rmimvc.cliente.IControladorRemoto;
import ar.edu.unlu.rmimvc.observer.IObservableRemoto;
import ar.unlu.rummyfinal.model.*;
import ar.unlu.rummyfinal.view.*;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Controlador implements IControladorRemoto {
    private IVista vista;
    private IRummy modelo;

    public Controlador(IVista vista) {
        this.vista = vista;
    }

    //----- LOGICA DE INICIO Y PARTIDA -----
    public void iniciarPartida(){
        int opcionModo = vista.pedirModoJuego();
        Modalidad modoSeleccionado;
        int limite = 0;
        try {
            switch (opcionModo) {
                case 1:
                    modoSeleccionado = Modalidad.TRAMPA;
                    break;
                case 3:
                    modoSeleccionado = Modalidad.PUNTOS;
                    limite = vista.pedirPuntajeLimite();
                    break;
                default:
                    modoSeleccionado = Modalidad.EXPRES;
                    modelo.configurarPartida(modoSeleccionado, limite);
                    buclePrincipal();
            }
        } catch (RemoteException e){
            e.printStackTrace();
        }
    }

    private void buclePrincipal() {
        try {
            while (!modelo.isJuegoTerminado()) {
                Jugador actual = modelo.getJugadorActual();

                vista.mostrarEstadoJuego(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), getJuegosBajadosString(), actual);
                robarCarta(vista.pedirOpcionRobar());
                vista.mostrarEstadoJuego(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), getJuegosBajadosString(), actual);

                boolean turnoTerminado = false;
                while (!turnoTerminado) {
                    int opcion = vista.pedirOpcionDescarte();
                    switch (opcion) {
                        case 1:
                            manejarBajadaDeJuego(actual);
                            vista.mostrarEstadoJuego(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), getJuegosBajadosString(), actual);
                            break;
                        case 2:
                            boolean descarteExitoso = manejarDescarte(actual);
                            if (descarteExitoso) {
                                turnoTerminado = true;
                            }
                            vista.limpiarConsola();
                            break;
                        case 3:
                            manejarEngancheJuego();
                            vista.mostrarEstadoJuego(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), getJuegosBajadosString(), actual);
                            break;
                        default:
                            vista.mostrarMensaje("Opción no válida.");
                    }
                    if (actual.getCantidadCartas() == 0) {
                        modelo.setGanador(actual);
                        turnoTerminado = true;
                    }
                }
            }
            // Cuando el modelo notifica JUEGO_TERMINADO, el método actualizar() se encarga
            // de mostrar el mensaje final. El bucle simplemente termina aquí.
        } catch (RemoteException e) {
            vista.mostrarMensaje("=============================================");
            vista.mostrarMensaje("ERROR: Se perdió la conexión con el servidor.");
            vista.mostrarMensaje("Detalle: " + e.getMessage());
            vista.mostrarMensaje("=============================================");
        }
    }

    //----- LOGICA DE ROBAR -----
    public void robarCarta(int opcion) {
        Carta cartaRobada;
        try {
            if (opcion == 1) {
                cartaRobada = modelo.robarDelMazo();
            } else {
                cartaRobada = modelo.robarDelPozo();
            }
            vista.mostrarMensaje(">>> Robaste un " + cartaRobada.toString());
        } catch (Exception e) {
            vista.mostrarMensaje(">>> " + e.getMessage());
        }
    }

    //----- LOGICA DE BAJAR/DESCARTAR/ENGANCHAR -----
    public boolean bajarJugada(String inputIndices) {
        ArrayList<Integer> indicesParseados = new ArrayList<>();
        try {
            String inputLimpio = inputIndices.replaceAll("\\s+", "");

            String[] indicesStr = inputLimpio.split(",");

            for (String s : indicesStr) {
                if (!s.isEmpty()) {
                    int indiceUsuario = Integer.parseInt(s);
                    int indiceReal = indiceUsuario - 1;
                    indicesParseados.add(indiceReal);
                }
            }
            Collections.sort(indicesParseados);
            return modelo.bajarJugada(indicesParseados);

        } catch (NumberFormatException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private void manejarBajadaDeJuego(Jugador actual) {
        String inputIndices = vista.pedirIndicesCartasBajada(actual.getCantidadCartas());

        boolean exito = bajarJugada(inputIndices);

        if (exito) {
            vista.mostrarMensaje(">>> Jugada bajada correctamente");
        } else {
            vista.mostrarMensaje(">>> Jugada inválida (verifica índices o reglas).");
        }
    }

    private void manejarEngancheJuego() {
        try {
            Jugador actual = modelo.getJugadorActual();
            List<Jugada> jugadasEnMesa = modelo.getAllJugadasEnMesa();

            if (jugadasEnMesa.isEmpty()) {
                vista.mostrarMensaje(">>> No hay jugadas en la mesa para enganchar.");
                return;
            }

            vista.mostrarMensaje("Selecciona la carta de tu mano que quieres enganchar: ");
            int indiceCartaUsuario = vista.pedirIndiceCartaDescarte(actual.getCantidadCartas());
            int indiceCartaModelo = indiceCartaUsuario - 1;

            int indiceJugadaUsuario = vista.pedirIndiceJugadaObjetivo(jugadasEnMesa);
            int indiceJugadaModelo = indiceJugadaUsuario - 1;

            boolean exito = modelo.engancharCarta(indiceJugadaModelo, indiceCartaModelo);
            if (exito) {
                vista.mostrarMensaje(">>> Carta enganchada exitosamente ");
                if (actual.getCantidadCartas() == 0) {
                    //actualizar(Evento.JUEGO_TERMINADO);
                }
            } else {
                vista.mostrarMensaje(">>> No se pudo enganchar. La carta no cumple la secuencia o el palo.");
            }

        } catch (RemoteException e) {
            vista.mostrarMensaje("=============================================");
            vista.mostrarMensaje("ERROR: Se perdió la conexión al intentar enganchar la carta.");
            vista.mostrarMensaje("Detalle: " + e.getMessage());
            vista.mostrarMensaje("=============================================");
        }
    }

    private boolean manejarDescarte(Jugador actual) {
        try {
            int indiceUsuario = vista.pedirIndiceCartaDescarte(actual.getCantidadCartas());
            int indiceModelo = indiceUsuario - 1;

            boolean exito = modelo.descartar(indiceModelo);

            if (exito) {
                vista.mostrarMensaje(">>> Has descartado correctamente.");
                if (actual.getCantidadCartas() == 0) {
                    return true;
                }
                return true;
            } else {
                vista.mostrarMensaje(">>> Error: No se pudo descartar la carta. Verifica el índice.");
                return false;
            }
        } catch (RemoteException e) {
            vista.mostrarMensaje("=============================================");
            vista.mostrarMensaje("ERROR: Se perdió la conexión al intentar enganchar la carta.");
            vista.mostrarMensaje("Detalle: " + e.getMessage());
            vista.mostrarMensaje("=============================================");
            return false;
        }
    }

    //GETTERS Y SETTERS
    public String getJuegosBajadosString() {
        StringBuilder sb = new StringBuilder();
        sb.append("--- JUGADAS BAJADAS (Mesa) ---\n");

        try {
            for (Jugador j : modelo.getJugadores()) {
                if (!j.getJugadasBajadas().isEmpty()) {
                    sb.append("  Jugador: ").append(j.getNombre()).append("\n");
                    for (Jugada jugada : j.getJugadasBajadas()) {
                        sb.append("    - ").append(jugada.toString()).append("\n");
                    }
                }
            }
        } catch (RemoteException e) {
            e.printStackTrace();
        }
        return sb.toString();
    }

    public boolean getJuegoFinalizado(){
        try {
            return modelo.isJuegoTerminado();
        } catch (RemoteException e) {
            e.printStackTrace();
            return false;
        }
    }

    private Jugador getGanador() {
        try {
            return modelo.getJugadores().stream()
                    .filter(Jugador::sinCartas)
                    .findFirst()
                    .orElse(modelo.getJugadorActual());
        } catch (RemoteException e) {
            e.printStackTrace();
            return null;
        }
    }


    @Override
    public <T extends IObservableRemoto> void setModeloRemoto(T modeloRemoto) throws RemoteException {
        this.modelo = (IRummy) modeloRemoto; //inyección de dependencias
    }

    @Override
    public void actualizar(IObservableRemoto modelo, Object cambio) throws RemoteException {
        // La librería rmimvc entrega como 'cambio' el objeto que el modelo
        // pasó a notificarObservadores(). Lo casteamos al enum Evento.
        if (!(cambio instanceof Evento)) return;
        Evento evento = (Evento) cambio;

        switch (evento) {
            case NUEVO_JUGADOR_CONECTADO:
                // Un nuevo jugador se unió a la sala de espera
                vista.mostrarMensaje("Un nuevo jugador se ha conectado. Jugadores: " + getCantidadJugadores());
                break;

            case INICIO_PARTIDA:
                // El servidor inició la ronda: arrancamos el bucle de juego
                vista.mostrarMensaje("\n¡La partida ha comenzado!");
                buclePrincipal();
                break;

            case TURNO_CAMBIADO:
                // El servidor avanzó el turno; en modo RMI el bucle
                // de cada cliente reacciona a este evento.
                // (El buclePrincipal ya consulta getJugadorActual en cada iteración)
                break;

            case CARTA_ROBADA:
                vista.mostrarMensaje("Se robó una carta del mazo/pozo.");
                break;

            case CARTA_DESCARTADA:
                vista.mostrarMensaje("Se descartó una carta.");
                break;

            case JUGADA_BAJADA:
                vista.mostrarMensaje("Se bajó una jugada a la mesa.");
                break;

            case RUMMY_DETECTADO:
                vista.mostrarMensaje(">>> ¡¡RUMMY!! ¡¡EL JUGADOR BAJÓ TODO DE GOLPE!! (Puntos x2)");
                break;

            case FIN_DE_RONDA:
                // El modelo ya calculó los puntos; le pedimos a la vista que los muestre
                vista.mostrarPuntajesParciales(this.modelo.getJugadores());
                break;

            case JUEGO_TERMINADO:
                try {
                    Jugador ganador = getGanador();
                    String nombre = (ganador != null) ? ganador.getNombre() : "desconocido";
                    vista.mostrarMensaje("=============================================");
                    vista.mostrarMensaje("== ¡El juego terminó! El ganador es: " + nombre + " ==");
                    vista.mostrarMensaje("=============================================");
                    vista.mostrarMensaje("= GRACIAS POR JUGAR AL RUMMY, VUELVA PRONTO =");
                } catch (Exception e) {
                    vista.mostrarMensaje("El juego ha terminado.");
                }
                break;

            default:
                // Eventos futuros que aún no tienen manejo en la vista
                break;
        }
    }

    public int getCantidadJugadores() {
        try {
            return this.modelo.getJugadores().size();
        } catch (RemoteException e) {
            e.printStackTrace();
            return -1;
        }
    }
}