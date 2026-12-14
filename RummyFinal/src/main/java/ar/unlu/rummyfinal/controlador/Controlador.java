package ar.unlu.rummyfinal.controlador;

import ar.edu.unlu.rmimvc.cliente.IControladorRemoto;
import ar.edu.unlu.rmimvc.observer.IObservableRemoto;
import ar.unlu.rummyfinal.excepciones.*;
import ar.unlu.rummyfinal.modelo.*;
import ar.unlu.rummyfinal.vista.*;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Controlador implements IControladorRemoto {
    private final IVista vista;
    private IRummy modelo;
    private int miIndice = -1;
    private String miNombre;
    private volatile boolean enSalaDeEspera = false;
    /** Si la partida se cortó (empate o desconexión), lo que quedó en la cola ya no se muestra. */
    private volatile boolean partidaCortada = false;
    /** true desde que este jugador está cerrando su juego: ya no atiende avisos. */
    private volatile boolean saliendo = false;

    /*
     * Todo lo que puede quedarse esperando al usuario se encola acá. Al ser un solo
     * hilo, las tareas se ejecutan de a una y en orden, y el aviso del modelo vuelve
     * enseguida sin dejar bloqueado al servidor.
     */
    private final ExecutorService colaDeVista = Executors.newSingleThreadExecutor(tarea -> {
        Thread hilo = new Thread(tarea, "rummy-turno");
        hilo.setDaemon(true);
        return hilo;
    });

    public Controlador(IVista vista) {
        this.vista = vista;
    }

    //------------------------------ LOBBY ------------------------------
    public void iniciarLobby() {
        try {
            unirseALaSala();

            if (modelo.getJugadores().get(miIndice).isLider()) {
                vista.mostrarEsAnfitrion();
                prepararPartida();
            }

            this.enSalaDeEspera = true;
            refrescarLobby();
            vista.esperarListo();
            modelo.marcarListo(modelo.getIndiceJugador(miNombre));
        } catch (SalaException e) {
            vista.mostrarError(e.getMessage());
        } catch (RemoteException e) {
            vista.mostrarErrorConexion(e.getMessage());
        }
    }

    /** Pide el nombre hasta que el modelo lo acepte. */
    private void unirseALaSala() throws RemoteException {
        while (true) {
            this.miNombre = vista.pedirNombre();
            try {
                this.miIndice = modelo.agregarJugador(miNombre);
                return;
            } catch (SalaException e) {
                vista.mostrarError(e.getMessage());
            }
        }
    }

    /** El anfitrión retoma la partida guardada o configura una nueva. */
    private void prepararPartida() throws RemoteException {
        List<String> guardados = modelo.getNombresPartidaGuardada();
        if (!guardados.isEmpty() && vista.pedirContinuarPartida(guardados)) {
            try {
                modelo.retomarPartidaGuardada();
                return;
            } catch (SalaException e) {
                vista.mostrarError(e.getMessage());
            }
        }
        elegirModoDeJuego();
    }

    private void refrescarLobby() throws RemoteException {
        //si alguien se fue de la sala, las posiciones cambiaron
        miIndice = modelo.getIndiceJugador(miNombre);
        vista.mostrarLobby(modelo.getJugadores(), miIndice, modelo.getNombresEsperados(), modelo.getRanking());
    }

    private void elegirModoDeJuego() throws RemoteException {
        Modalidad modo = vista.pedirModoJuego();
        int limite = (modo == Modalidad.PUNTOS) ? vista.pedirPuntajeLimite() : 0;
        modelo.configurarModoLobby(modo, limite);
    }

    //------------------------------ TURNO ------------------------------
    //"aviso" es lo que hay que contarle al usuario después de redibujar la pantalla
    private void atenderTurno(Runnable aviso) throws RemoteException {
        if (modelo.isJuegoTerminado()) return;

        if (modelo.getIndiceJugadorActual() != miIndice) {
            refrescarEstadoEspera();
            aviso.run();
            return;
        }
        jugarMiTurno(aviso);
    }

    private void jugarMiTurno(Runnable aviso) throws RemoteException {
        //el modelo dice cuándo cambió el turno y en qué fase está
        int turno = modelo.getNumeroTurno();
        while (!modelo.isJuegoTerminado() && modelo.getNumeroTurno() == turno) {
            refrescarEstadoMiTurno();
            aviso.run();
            try {
                aviso = modelo.getFaseTurno() == FaseTurno.ROBAR ? robarCarta() : jugarCartas();
            } catch (ReglaException e) {
                String motivo = e.getMessage();
                aviso = () -> vista.mostrarError(motivo);
            }
        }
    }

    private Runnable robarCarta() throws RemoteException, ReglaException {
        Carta carta = vista.pedirRobarDelPozo()
                ? modelo.robarDelPozo(miIndice)
                : modelo.robarDelMazo(miIndice);
        return () -> vista.mostrarCartaRobada(carta);
    }

    private Runnable jugarCartas() throws RemoteException, ReglaException {
        return switch (vista.pedirAccion()) {
            case BAJAR -> bajarJugada();
            case DESCARTAR -> descartar();
            case ENGANCHAR -> engancharCarta();
        };
    }

    private Runnable bajarJugada() throws RemoteException, ReglaException {
        List<Integer> cartas = vista.pedirCartasABajar(cantidadDeMisCartas());
        if (cartas.isEmpty()) {
            return vista::mostrarAccionCancelada;
        }
        modelo.bajarJugada(miIndice, new ArrayList<>(cartas));
        return vista::mostrarJugadaBajada;
    }

    private Runnable descartar() throws RemoteException, ReglaException {
        int carta = vista.pedirCartaADescartar(cantidadDeMisCartas());
        if (carta == IVista.CANCELADO) {
            return vista::mostrarAccionCancelada;
        }
        modelo.descartar(miIndice, carta);
        return vista::mostrarDescarte;
    }

    private Runnable engancharCarta() throws RemoteException, ReglaException {
        List<Jugada> jugadasEnMesa = modelo.getAllJugadasEnMesa();
        if (jugadasEnMesa.isEmpty()) {
            return vista::mostrarSinJugadasEnMesa;
        }
        int carta = vista.pedirCartaAEnganchar(cantidadDeMisCartas());
        if (carta == IVista.CANCELADO) {
            return vista::mostrarAccionCancelada;
        }
        int jugada = vista.pedirJugadaDestino(jugadasEnMesa);
        if (jugada == IVista.CANCELADO) {
            return vista::mostrarAccionCancelada;
        }
        modelo.engancharCarta(miIndice, jugada, carta);
        return vista::mostrarEnganche;
    }

    private int cantidadDeMisCartas() throws RemoteException {
        return modelo.getJugadores().get(miIndice).getCantidadCartas();
    }

    //------------------------------ EMPATE ------------------------------
    /** Lo llama la vista cuando el jugador toca el botón de empate. */
    public void proponerEmpate() {
        //en otro hilo: puede tocarlo en cualquier momento, sea o no su turno
        enSegundoPlano(() -> {
            try {
                modelo.proponerEmpate(miIndice);
            } catch (EmpateException e) {
                vista.mostrarError(e.getMessage());
            }
        });
    }

    private void responderEmpate(String quienPropone) throws RemoteException {
        boolean acepto = vista.pedirRespuestaEmpate(quienPropone);
        try {
            modelo.responderEmpate(miIndice, acepto);
        } catch (EmpateException e) {
            //otro jugador ya la rechazó: no queda nada que responder
        }
    }

    //------------------------------ SALIR ------------------------------
    /** Lo llama la vista cuando el jugador toca "Salir" o cierra la ventana. */
    public void salir() {
        if (modelo == null) return; //no llegó a conectarse: solo se cierra la ventana
        saliendo = true;
        try {
            modelo.removerObservador(this); //el servidor deja de avisarle a este cliente
            if (miIndice >= 0) {
                modelo.abandonar(miNombre);
            }
        } catch (RemoteException e) {
            //si el servidor ya no responde, se sale igual
        }
        System.exit(0);
    }

    //------------------------------ PANTALLAS ------------------------------
    private void refrescarEstadoMiTurno() throws RemoteException {
        vista.mostrarMiTurno(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), modelo.getJugadores(), miIndice);
    }

    private void refrescarEstadoEspera() throws RemoteException {
        vista.mostrarEsperandoTurno(modelo.getTopePozo(), modelo.getCantidadCartasMazo(), modelo.getJugadores(), miIndice, modelo.getIndiceJugadorActual());
    }

    /** Si el que juega es otro, actualiza la pantalla de espera contando qué hizo. */
    private void avisarJugadaAjena(Evento evento) throws RemoteException {
        if (miIndice < 0 || modelo.getIndiceJugadorActual() == miIndice) return;

        refrescarEstadoEspera();
        vista.mostrarJugadaAjena(modelo.getJugadorActual().getNombre(), evento);
    }

    //----- AVISOS DEL MODELO (Observer) -----
    private interface Tarea {
        void ejecutar() throws RemoteException;
    }

    private void encolar(Tarea tarea) {
        colaDeVista.execute(() -> {
            if (partidaCortada) return;
            ejecutar(tarea);
        });
    }

    /** Para lo que no puede esperar en la cola (la cola puede estar esperando una jugada). */
    private void enSegundoPlano(Tarea tarea) {
        Thread hilo = new Thread(() -> ejecutar(tarea), "rummy-empate");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void ejecutar(Tarea tarea) {
        try {
            tarea.ejecutar();
        } catch (RemoteException e) {
            vista.mostrarErrorConexion(e.getMessage());
        }
    }

    @Override
    public <T extends IObservableRemoto> void setModeloRemoto(T modeloRemoto) throws RemoteException {
        this.modelo = (IRummy) modeloRemoto; //inyección de dependencias
    }

    @Override
    public void actualizar(IObservableRemoto modelo, Object cambio) throws RemoteException {
        //la librería rmimvc entrega como "cambio" el objeto que el modelo pasó a notificarObservadores(). Lo casteamos al enum Evento.
        if (saliendo || !(cambio instanceof Evento evento)) return;

        switch (evento) {
            case NUEVO_JUGADOR_CONECTADO:
            case JUGADOR_LISTO:
                if (enSalaDeEspera && !this.modelo.isJuegoIniciado()) {
                    refrescarLobby();
                }
                break;

            case INICIO_PARTIDA:
                //este aviso llega en cada ronda; solo la primera vez se viene de la sala
                boolean primeraRonda = enSalaDeEspera;
                enSalaDeEspera = false;
                //al retomar una partida el orden de turnos puede ser otro que el de entrada
                miIndice = this.modelo.getIndiceJugador(miNombre);
                //solo en partidas nuevas: quien retoma una guardada ya conoce las reglas
                //se encola: el turno se dibuja recién cuando el jugador cierra el cartel
                if (primeraRonda && this.modelo.getNombresEsperados().isEmpty()) {
                    encolar(vista::mostrarReglas);
                }
                encolar(() -> atenderTurno(vista::mostrarComienzoDeRonda));
                break;

            case TURNO_CAMBIADO:
                encolar(() -> atenderTurno(() -> { }));
                break;

            case CARTA_ROBADA:
            case CARTA_DESCARTADA:
            case JUGADA_BAJADA:
                avisarJugadaAjena(evento);
                break;

            case ERROR_GUARDADO:
                vista.mostrarErrorGuardado();
                break;

            case MAZO_RECICLADO:
                vista.mostrarMazoReciclado();
                break;

            case RUMMY_DETECTADO:
                String quienCorto = this.modelo.getJugadorActual().getNombre();
                encolar(() -> vista.mostrarRummy(quienCorto));
                break;

            case FIN_DE_RONDA:
                //se leen los puntajes ahora y se muestran cuando la vista esté libre
                List<Jugador> puntajes = this.modelo.getJugadores();
                encolar(() -> vista.mostrarPuntajesParciales(puntajes));
                break;

            case EMPATE_PROPUESTO:
                String quienPropone = this.modelo.getNombreProponenteEmpate();
                if (quienPropone.equals(miNombre)) {
                    vista.mostrarEsperandoRespuestasEmpate();
                } else {
                    enSegundoPlano(() -> responderEmpate(quienPropone));
                }
                break;

            case EMPATE_RECHAZADO:
                vista.mostrarEmpateRechazado(this.modelo.getNombreRechazoEmpate());
                break;

            case EMPATE_ACORDADO:
                //no se encola: la vista tiene que cortar la jugada que esté esperando
                partidaCortada = true;
                vista.mostrarEmpate(this.modelo.getRanking());
                break;

            case PARTIDA_SUSPENDIDA:
                //quien todavía no entró a la sala no tiene partida que cortar
                if (miIndice < 0) break;
                partidaCortada = true;
                vista.mostrarPartidaSuspendida(this.modelo.getMotivoSuspension());
                break;

            case JUEGO_TERMINADO:
                String ganador = this.modelo.getGanador().getNombre();
                List<PuntajeRanking> ranking = this.modelo.getRanking();
                encolar(() -> vista.mostrarGanador(ganador, ranking));
                break;
        }
    }
}