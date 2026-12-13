package ar.unlu.rummyfinal.modelo;

import ar.edu.unlu.rmimvc.observer.IObservadorRemoto;
import ar.edu.unlu.rmimvc.observer.ObservableRemoto;
import ar.unlu.rummyfinal.excepciones.*;
import ar.unlu.rummyfinal.serializacion.Serializador;

import java.io.File;
import java.io.Serializable;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CopyOnWriteArrayList;

/*
 * Las acciones son synchronized para que no se ejecuten dos a la vez.
 * Los getters NO: los clientes consultan el modelo mientras se los notifica,
 * y si fueran synchronized el servidor quedaría bloqueado esperándose a sí mismo.
 */
public class Rummy extends ObservableRemoto implements IRummy {
    // Lista propia: permite que un cliente caído no corte el aviso a los demás
    private final List<IObservadorRemoto> observadores = new CopyOnWriteArrayList<>();
    private final List<Jugador> jugadores;
    private final ArrayList<Carta> pilaDescarte;
    private static Rummy instancia;
    private Mazo mazo;
    private int indiceJugadorActual;
    private int indiceMano; // quién empieza la ronda
    private int numeroTurno;
    private FaseTurno faseTurno;
    private boolean jugoEnEsteTurno;
    private Jugador ganador;
    private boolean juegoIniciado = false;
    private boolean juegoTerminado = false;
    private Modalidad modalidad;
    private int puntajeLimite;
    private PartidaGuardada partidaARetomar; // null si la partida es nueva
    private boolean empatePendiente = false;
    private final Set<Integer> aceptanEmpate = new HashSet<>();
    private String nombreProponenteEmpate;
    private String nombreRechazoEmpate;
    private String motivoSuspension;
    private static final int MILIS_ENTRE_CONTROLES = 2000;
    private static final String ARCHIVO_PARTIDA = "partida.dat";
    private final Ranking ranking = new Ranking("ranking.dat");

    public Rummy() {
        this.jugadores = new CopyOnWriteArrayList<>();
        this.mazo = new Mazo();
        this.pilaDescarte = new ArrayList<>();
        this.indiceJugadorActual = 0;
        this.faseTurno = FaseTurno.ROBAR;
        this.ganador = null;
    }

    public static IRummy getInstancia() throws RemoteException {
        if (instancia == null){
            instancia = new Rummy();
        }
        return instancia;
    }

    //----- LOBBY -----
    @Override
    public synchronized int agregarJugador(String nombreJugador) throws RemoteException, SalaException {
        // 1. Validaciones: solo se puede unir si la partida AÚN no comenzó
        if (this.juegoIniciado) {
            throw new SalaException("La partida ya ha comenzado, no puedes unirte ahora.");
        }
        if (jugadores.size() >= 4) {
            throw new SalaException("La sala está llena.");
        }
        // El nombre identifica al jugador en el ranking y en la partida guardada
        if (getIndiceJugador(nombreJugador) >= 0) {
            throw new SalaException("Ya hay un jugador con ese nombre.");
        }
        List<String> esperados = getNombresEsperados();
        if (!esperados.isEmpty() && !esperados.contains(nombreJugador)) {
            throw new SalaException("Se está retomando una partida de: " + String.join(", ", esperados));
        }

        // 2. Crear y agregar el jugador (el primero en entrar es el líder de la sala)
        Jugador nuevo = new Jugador(nombreJugador);
        nuevo.setLider(jugadores.isEmpty());
        jugadores.add(nuevo);
        int indice = jugadores.size() - 1;

        // 3. Notificar a las vistas que alguien entró (para que actualicen el lobby)
        notificarObservadores(Evento.NUEVO_JUGADOR_CONECTADO);
        return indice;
    }

    @Override
    public synchronized void configurarModoLobby(Modalidad modo, int limitePuntos) throws RemoteException {
        this.modalidad = modo;
        this.puntajeLimite = limitePuntos;
    }

    @Override
    public synchronized void marcarListo(int indiceJugador) throws RemoteException, SalaException {
        if (indiceJugador < 0 || indiceJugador >= jugadores.size()) {
            throw new SalaException("Índice de jugador inválido.");
        }
        jugadores.get(indiceJugador).marcarListo();
        notificarObservadores(Evento.JUGADOR_LISTO);
        iniciarSiEstanTodosListos();
    }

    private void iniciarSiEstanTodosListos() throws RemoteException {
        int necesarios = (partidaARetomar == null) ? 2 : partidaARetomar.jugadores.size();
        boolean todosListos = jugadores.size() >= necesarios
                && jugadores.stream().allMatch(Jugador::isListo);

        if (todosListos && !this.juegoIniciado) {
            iniciarPartida();
        }
    }

    //----- OBSERVADORES Y CONEXIONES -----
    @Override
    public void agregarObservador(IObservadorRemoto observador) {
        this.observadores.add(observador);
    }

    @Override
    public void removerObservador(IObservadorRemoto observador) {
        this.observadores.remove(observador);
    }

    @Override
    public void notificarObservadores(Object evento) {
        for (IObservadorRemoto observador : this.observadores) {
            try {
                observador.actualizar(this, evento);
            } catch (RemoteException e) {
                // Ese cliente ya no responde: se lo quita y se sigue avisando al resto
                this.observadores.remove(observador);
                // En otro hilo, para suspender recién cuando termine la acción en curso
                new Thread(this::suspenderPorDesconexion).start();
            }
        }
    }

    private synchronized void suspenderPorDesconexion() {
        suspenderPartida("Un jugador se desconectó.");
    }

    @Override
    public synchronized void abandonar(String nombre) throws RemoteException {
        if (this.juegoIniciado) {
            suspenderPartida(nombre + " salió del juego.");
        } else if (jugadores.removeIf(j -> j.getNombre().equals(nombre))) {
            // Todavía en la sala: se libera su lugar
            if (jugadores.isEmpty()) {
                this.partidaARetomar = null;
                return;
            }
            jugadores.getFirst().setLider(true);
            notificarObservadores(Evento.NUEVO_JUGADOR_CONECTADO);
            iniciarSiEstanTodosListos();
        }
    }

    /** Sin un jugador no se puede seguir. La partida guardada queda para retomarla después. */
    private void suspenderPartida(String motivo) {
        if (!this.juegoIniciado || this.juegoTerminado) return;

        this.juegoTerminado = true;
        this.empatePendiente = false;
        this.motivoSuspension = motivo;
        notificarObservadores(Evento.PARTIDA_SUSPENDIDA);
    }

    /**
     * Avisa cada tanto durante la partida: así se detecta un cliente caído
     * aunque justo sea su turno y nadie más pueda jugar.
     */
    private void vigilarConexiones() {
        new Timer(true).schedule(new TimerTask() {
            @Override
            public void run() {
                if (!controlarConexiones()) cancel();
            }
        }, MILIS_ENTRE_CONTROLES, MILIS_ENTRE_CONTROLES);
    }

    /** false cuando la partida ya terminó y no hace falta seguir controlando. */
    private synchronized boolean controlarConexiones() {
        if (this.juegoTerminado) return false;
        notificarObservadores(Evento.CONTROL_DE_CONEXION);
        return true;
    }

    //----- PARTIDA GUARDADA -----
    @Override
    public List<String> getNombresPartidaGuardada() throws RemoteException {
        PartidaGuardada partida = leerPartida();
        return (partida != null) ? partida.getNombres() : new ArrayList<>();
    }

    @Override
    public synchronized void retomarPartidaGuardada() throws RemoteException, SalaException {
        PartidaGuardada partida = leerPartida();
        if (partida == null) {
            throw new SalaException("No hay ninguna partida guardada.");
        }
        if (this.juegoIniciado) {
            throw new SalaException("La partida ya ha comenzado.");
        }
        if (!jugadores.stream().allMatch(j -> partida.getNombres().contains(j.getNombre()))) {
            throw new SalaException("Hay jugadores en la sala que no estaban en esa partida.");
        }
        this.partidaARetomar = partida;
        notificarObservadores(Evento.NUEVO_JUGADOR_CONECTADO); // la sala cambió
    }

    @Override
    public List<String> getNombresEsperados() throws RemoteException {
        return (partidaARetomar != null) ? partidaARetomar.getNombres() : new ArrayList<>();
    }

    @Override
    public int getIndiceJugador(String nombre) throws RemoteException {
        for (int i = 0; i < jugadores.size(); i++) {
            if (jugadores.get(i).getNombre().equals(nombre)) {
                return i;
            }
        }
        return -1;
    }

    //----- EMPATE -----
    @Override
    public synchronized void proponerEmpate(int indiceJugador) throws RemoteException, EmpateException {
        validarJugadorEnPartida(indiceJugador);
        if (this.empatePendiente) {
            throw new EmpateException("Ya hay una propuesta de empate esperando respuesta.");
        }
        this.empatePendiente = true;
        this.nombreProponenteEmpate = jugadores.get(indiceJugador).getNombre();
        this.aceptanEmpate.clear();
        this.aceptanEmpate.add(indiceJugador); // quien lo propone ya está de acuerdo
        notificarObservadores(Evento.EMPATE_PROPUESTO);
    }

    @Override
    public synchronized void responderEmpate(int indiceJugador, boolean acepta)
            throws RemoteException, EmpateException {
        validarJugadorEnPartida(indiceJugador);
        if (!this.empatePendiente) {
            throw new EmpateException("No hay ninguna propuesta de empate.");
        }
        if (!acepta) {
            // Alcanza con que uno no quiera para que se siga jugando
            this.empatePendiente = false;
            this.nombreRechazoEmpate = jugadores.get(indiceJugador).getNombre();
            notificarObservadores(Evento.EMPATE_RECHAZADO);
            return;
        }
        this.aceptanEmpate.add(indiceJugador);
        if (this.aceptanEmpate.size() == this.jugadores.size()) {
            terminarEnEmpate();
        }
    }

    /** Todos aceptaron: la partida termina sin ganador, sin sumar puntos ni victorias al ranking. */
    private void terminarEnEmpate() throws RemoteException {
        this.empatePendiente = false;
        this.ganador = null;
        this.juegoTerminado = true;
        new File(ARCHIVO_PARTIDA).delete(); // ya no hay nada que retomar
        notificarObservadores(Evento.EMPATE_ACORDADO);
    }

    private void validarJugadorEnPartida(int indiceJugador) throws EmpateException {
        if (!this.juegoIniciado || this.juegoTerminado) {
            throw new EmpateException("No hay una partida en curso.");
        }
        if (indiceJugador < 0 || indiceJugador >= jugadores.size()) {
            throw new EmpateException("Índice de jugador inválido.");
        }
    }

    //----- ACCIONES DEL TURNO -----
    @Override
    public synchronized Carta robarDelMazo(int indiceJugador) throws RemoteException, TurnoInvalidoException, SinCartasException {
        validarTurno(indiceJugador, FaseTurno.ROBAR);
        if (this.mazo.estaVacio()) {
            reciclarPilaDescarte();
        }
        if (this.mazo.estaVacio()) {
            throw new SinCartasException("No quedan cartas en el mazo, robá del pozo.");
        }
        return recibirCartaRobada(this.mazo.sacarCarta());
    }

    @Override
    public synchronized Carta robarDelPozo(int indiceJugador) throws RemoteException, TurnoInvalidoException, SinCartasException {
        validarTurno(indiceJugador, FaseTurno.ROBAR);
        if (this.pilaDescarte.isEmpty()) {
            throw new SinCartasException("El pozo está vacío, robá del mazo.");
        }
        return recibirCartaRobada(this.pilaDescarte.removeLast());
    }

    @Override
    public synchronized void bajarJugada(int indiceJugador, ArrayList<Integer> indices)
            throws RemoteException, TurnoInvalidoException, CartaInexistenteException, JugadaInvalidaException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();

        if (new HashSet<>(indices).size() != indices.size()) {
            throw new JugadaInvalidaException("No se puede usar dos veces la misma carta.");
        }
        ArrayList<Carta> cartasElegidas = new ArrayList<>();
        for (int indice : indices) {
            Carta carta = actual.getCartaEnMano(indice);
            if (carta == null) {
                throw new CartaInexistenteException("No tenés una carta en la posición " + (indice + 1) + ".");
            }
            cartasElegidas.add(carta);
        }

        Jugada jugada = crearJugada(cartasElegidas);

        // Se quitan de la mayor posición a la menor para no correr las que faltan
        ArrayList<Integer> deMayorAMenor = new ArrayList<>(indices);
        deMayorAMenor.sort(Collections.reverseOrder());
        for (int indice : deMayorAMenor) {
            actual.descartarCarta(indice);
        }
        actual.addJugadaBajada(jugada);

        terminarJugada(actual);
    }

    @Override
    public synchronized void engancharCarta(int indiceJugador, int indiceJugadaGlobal, int indiceCartaMano)
            throws RemoteException, TurnoInvalidoException, CartaInexistenteException, EngancheInvalidoException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();
        List<Jugada> jugadasEnMesa = getAllJugadasEnMesa();

        if (indiceJugadaGlobal < 0 || indiceJugadaGlobal >= jugadasEnMesa.size()) {
            throw new EngancheInvalidoException("Esa jugada no existe.");
        }
        Carta carta = actual.getCartaEnMano(indiceCartaMano);
        if (carta == null) {
            throw new CartaInexistenteException("No tenés una carta en esa posición.");
        }
        if (!jugadasEnMesa.get(indiceJugadaGlobal).intentarEnganchar(carta)) {
            throw new EngancheInvalidoException("La carta no cumple la secuencia o el palo de esa jugada.");
        }
        actual.getMano().remove(carta);

        terminarJugada(actual);
    }

    @Override
    public synchronized void descartar(int indiceJugador, int indiceCarta)
            throws RemoteException, TurnoInvalidoException, CartaInexistenteException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();

        Carta cartaDescartada = actual.descartarCarta(indiceCarta);
        if (cartaDescartada == null) {
            throw new CartaInexistenteException("No tenés una carta en esa posición.");
        }
        this.pilaDescarte.add(cartaDescartada);
        notificarObservadores(Evento.CARTA_DESCARTADA);

        if (actual.sinCartas()) {
            procesarCorte(actual);
        } else {
            if (this.jugoEnEsteTurno) {
                actual.marcarQueYaBajoCartas();
            }
            siguienteTurno();
        }
    }

    //----- REGLAS INTERNAS -----
    private void iniciarPartida() throws RemoteException {
        if (this.modalidad == null) {
            this.modalidad = Modalidad.EXPRES;
        }
        this.juegoIniciado = true;
        this.juegoTerminado = false;
        if (this.partidaARetomar == null) {
            this.indiceMano = new Random().nextInt(this.jugadores.size()); // la mano se sortea
            iniciarRonda();
        } else {
            restaurarPartida();
        }
        vigilarConexiones();
    }

    /** Deja jugadores, cartas y turno como estaban al guardar. */
    private void restaurarPartida() throws RemoteException {
        // Se respeta el orden de turnos guardado, aunque hayan entrado en otro orden
        String lider = this.jugadores.getFirst().getNombre();
        this.jugadores.clear();
        this.jugadores.addAll(partidaARetomar.jugadores);
        // El líder es el de esta sala, no el de la partida guardada
        for (Jugador j : this.jugadores) {
            j.setLider(j.getNombre().equals(lider));
        }
        this.mazo = partidaARetomar.mazo;
        this.pilaDescarte.clear();
        this.pilaDescarte.addAll(partidaARetomar.pilaDescarte);
        this.modalidad = partidaARetomar.modalidad;
        this.puntajeLimite = partidaARetomar.puntajeLimite;
        this.indiceMano = partidaARetomar.indiceMano;
        comenzarTurno(partidaARetomar.indiceJugadorActual);
        notificarObservadores(Evento.INICIO_PARTIDA);
    }

    private void iniciarRonda() throws RemoteException {
        this.mazo = new Mazo(); // Mazo nuevo y fresco
        this.pilaDescarte.clear();

        for(Jugador j : jugadores) {
            j.resetearMano();
        }

        if (this.modalidad != Modalidad.TRAMPA) {
            this.mazo.barajar();
        }

        int cartasARepartir = (this.jugadores.size() == 2) ? 10 : 7;
        for (Jugador j : this.jugadores) {
            for (int i = 0; i < cartasARepartir; i++) {
                j.addCarta(this.mazo.sacarCarta());
            }
        }
        // Se da vuelta una carta del mazo para empezar el pozo
        this.pilaDescarte.add(this.mazo.sacarCarta());

        comenzarTurno(this.indiceMano);
        guardarPartida();
        notificarObservadores(Evento.INICIO_PARTIDA);
    }

    private void comenzarTurno(int indiceJugador) {
        this.indiceJugadorActual = indiceJugador;
        this.numeroTurno++;
        this.faseTurno = FaseTurno.ROBAR;
        this.jugoEnEsteTurno = false;
    }

    private void siguienteTurno() throws RemoteException {
        // Avanza al siguiente jugador de forma circular
        comenzarTurno((this.indiceJugadorActual + 1) % this.jugadores.size());
        guardarPartida();
        notificarObservadores(Evento.TURNO_CAMBIADO);
    }

    private void validarTurno(int indiceJugador, FaseTurno faseRequerida) throws TurnoInvalidoException {
        if (!this.juegoIniciado || this.juegoTerminado) {
            throw new TurnoInvalidoException("No hay una partida en curso.");
        }
        if (indiceJugador != this.indiceJugadorActual) {
            throw new TurnoInvalidoException("No es tu turno.");
        }
        if (this.empatePendiente) {
            throw new TurnoInvalidoException("Esperá a que todos respondan la propuesta de empate.");
        }
        if (this.faseTurno != faseRequerida) {
            throw new TurnoInvalidoException(faseRequerida == FaseTurno.ROBAR
                    ? "Ya robaste en este turno."
                    : "Primero tenés que robar una carta.");
        }
    }

    private Carta recibirCartaRobada(Carta carta) throws RemoteException {
        getJugadorActual().addCarta(carta);
        this.faseTurno = FaseTurno.JUGAR;
        notificarObservadores(Evento.CARTA_ROBADA);
        return carta;
    }

    private Jugada crearJugada(ArrayList<Carta> cartas) throws JugadaInvalidaException {
        Jugada pierna = new Pierna();
        pierna.setCartas(cartas); // setCartas guarda una copia
        if (pierna.esValida()) {
            return pierna;
        }
        Jugada escalera = new Escalera();
        escalera.setCartas(cartas);
        if (escalera.esValida()) {
            return escalera;
        }
        throw new JugadaInvalidaException("Esas cartas no forman una escalera ni una pierna.");
    }

    /** Común a bajar y enganchar: si el jugador se quedó sin cartas, corta la ronda. */
    private void terminarJugada(Jugador actual) throws RemoteException {
        this.jugoEnEsteTurno = true;
        notificarObservadores(Evento.JUGADA_BAJADA);
        if (actual.sinCartas()) {
            procesarCorte(actual);
        }
    }

    private void reciclarPilaDescarte() throws RemoteException {
        if (this.pilaDescarte.size() <= 1) return;

        // La carta de arriba queda en el pozo; el resto vuelve al mazo
        Carta tope = this.pilaDescarte.removeLast();
        this.mazo.recargar(this.pilaDescarte);
        this.mazo.barajar();
        this.pilaDescarte.clear();
        this.pilaDescarte.add(tope);
        notificarObservadores(Evento.MAZO_RECICLADO);
    }

    private void procesarCorte(Jugador cortador) throws RemoteException {
        // RUMMY: el cortador bajó todo de una vez (nunca había bajado antes)
        boolean esRummy = !cortador.haBajadoEnTurnosAnteriores();
        int multiplicador = esRummy ? 2 : 1;

        for (Jugador j : this.jugadores) {
            if (!j.equals(cortador)) {
                j.sumarPuntos(j.calcularPuntosEnMano() * multiplicador);
            }
        }

        if (esRummy) {
            notificarObservadores(Evento.RUMMY_DETECTADO);
        }
        notificarObservadores(Evento.FIN_DE_RONDA);
        verificarLimiteDePuntos();
    }

    private void verificarLimiteDePuntos() throws RemoteException {
        // EXPRES y TRAMPA son a una sola ronda; PUNTOS sigue hasta que alguien llega al límite
        boolean terminaElJuego = this.modalidad != Modalidad.PUNTOS
                || this.jugadores.stream().anyMatch(j -> j.getPuntajeAcumulado() >= this.puntajeLimite);

        if (!terminaElJuego) {
            // La ronda siguiente la empieza el jugador a la izquierda del que empezó esta
            this.indiceMano = (this.indiceMano + 1) % this.jugadores.size();
            iniciarRonda();
            return;
        }
        // Gana quien menos puntos acumuló
        this.ganador = this.jugadores.stream()
                .min(Comparator.comparingInt(Jugador::getPuntajeAcumulado))
                .orElse(null);
        this.juegoTerminado = true;
        new File(ARCHIVO_PARTIDA).delete(); // ya no hay nada que retomar
        // Las partidas en modo Trampa son de prueba y no cuentan para el ranking
        if (this.modalidad != Modalidad.TRAMPA && !this.ranking.registrarVictoria(this.ganador.getNombre())) {
            notificarObservadores(Evento.ERROR_GUARDADO);
        }
        notificarObservadores(Evento.JUEGO_TERMINADO);
    }

    //----- PERSISTENCIA -----
    private void guardarPartida() throws RemoteException {
        PartidaGuardada partida = new PartidaGuardada(jugadores, mazo, pilaDescarte,
                indiceJugadorActual, indiceMano, modalidad, puntajeLimite);
        if (!new Serializador(ARCHIVO_PARTIDA).writeOneObject(partida)) {
            notificarObservadores(Evento.ERROR_GUARDADO);
        }
    }

    private PartidaGuardada leerPartida() {
        if (!new File(ARCHIVO_PARTIDA).exists()) {
            return null;
        }
        return (PartidaGuardada) new Serializador(ARCHIVO_PARTIDA).readFirstObject();
    }

    //----- GETTERS -----
    @Override
    public List<PuntajeRanking> getRanking() throws RemoteException {
        return ranking.getTop();
    }

    @Override
    public List<Jugada> getAllJugadasEnMesa() throws RemoteException {
        List<Jugada> todas = new ArrayList<>();
        for (Jugador j : jugadores) {
            todas.addAll(j.getJugadasBajadas());
        }
        return todas;
    }

    @Override
    public Carta getTopePozo() throws RemoteException {
        if (this.pilaDescarte.isEmpty()) {
            return null;
        }
        return this.pilaDescarte.getLast();
    }

    @Override
    public Jugador getJugadorActual() throws RemoteException {
        return jugadores.get(indiceJugadorActual);
    }

    @Override
    public List<Jugador> getJugadores() throws RemoteException {
        return this.jugadores;
    }

    @Override
    public String getMotivoSuspension() throws RemoteException {
        return motivoSuspension;
    }

    @Override
    public String getNombreProponenteEmpate() throws RemoteException {
        return nombreProponenteEmpate;
    }

    @Override
    public String getNombreRechazoEmpate() throws RemoteException {
        return nombreRechazoEmpate;
    }

    @Override
    public Jugador getGanador() throws RemoteException {
        return this.ganador;
    }

    @Override
    public int getCantidadCartasMazo() throws RemoteException {
        return mazo.getCantidadCartas();
    }

    @Override
    public int getIndiceJugadorActual() throws RemoteException {
        return indiceJugadorActual;
    }

    @Override
    public int getNumeroTurno() throws RemoteException {
        return numeroTurno;
    }

    @Override
    public FaseTurno getFaseTurno() throws RemoteException {
        return faseTurno;
    }

    @Override
    public boolean isJuegoIniciado() throws RemoteException {
        return juegoIniciado;
    }

    @Override
    public boolean isJuegoTerminado() throws RemoteException {
        return juegoTerminado;
    }
}
