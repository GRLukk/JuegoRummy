package ar.unlu.rummyfinal.model;

import ar.edu.unlu.rmimvc.observer.ObservableRemoto;
import ar.unlu.rummyfinal.services.Serializador;

import java.io.File;
import java.io.Serializable;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/*
 * Las acciones son synchronized para que no se ejecuten dos a la vez.
 * Los getters NO: los clientes consultan el modelo mientras se los notifica,
 * y si fueran synchronized el servidor quedaría bloqueado esperándose a sí mismo.
 */
public class Rummy extends ObservableRemoto implements IRummy, Serializable {
    private final List<Jugador> jugadores;
    private final ArrayList<Carta> pilaDescarte;
    private static Rummy instancia;
    private Mazo mazo;
    private int indiceJugadorActual;
    private int numeroTurno;
    private FaseTurno faseTurno;
    private boolean jugoEnEsteTurno;
    private Jugador ganador;
    private boolean juegoIniciado = false;
    private boolean juegoTerminado = false;
    private Modalidad modalidad;
    private int puntajeLimite;
    private PartidaGuardada partidaARetomar; // null si la partida es nueva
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
    public synchronized int agregarJugador(String nombreJugador) throws RemoteException, ReglaException {
        // 1. Validaciones: solo se puede unir si la partida AÚN no comenzó
        if (this.juegoIniciado) {
            throw new ReglaException("La partida ya ha comenzado, no puedes unirte ahora.");
        }
        if (jugadores.size() >= 4) {
            throw new ReglaException("La sala está llena.");
        }
        // El nombre identifica al jugador en el ranking y en la partida guardada
        if (getIndiceJugador(nombreJugador) >= 0) {
            throw new ReglaException("Ya hay un jugador con ese nombre.");
        }
        List<String> esperados = getNombresEsperados();
        if (!esperados.isEmpty() && !esperados.contains(nombreJugador)) {
            throw new ReglaException("Se está retomando una partida de: " + String.join(", ", esperados));
        }

        // 2. Crear y agregar el jugador
        jugadores.add(new Jugador(nombreJugador));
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
    public synchronized void marcarListo(int indiceJugador) throws RemoteException, ReglaException {
        if (indiceJugador < 0 || indiceJugador >= jugadores.size()) {
            throw new ReglaException("Índice de jugador inválido.");
        }
        jugadores.get(indiceJugador).marcarListo();
        notificarObservadores(Evento.JUGADOR_LISTO);

        int necesarios = (partidaARetomar == null) ? 2 : partidaARetomar.jugadores.size();
        boolean todosListos = jugadores.size() >= necesarios
                && jugadores.stream().allMatch(Jugador::isListo);

        if (todosListos && !this.juegoIniciado) {
            iniciarPartida();
        }
    }

    //----- PARTIDA GUARDADA -----
    @Override
    public List<String> getNombresPartidaGuardada() throws RemoteException {
        PartidaGuardada partida = leerPartida();
        return (partida != null) ? partida.getNombres() : new ArrayList<>();
    }

    @Override
    public synchronized void retomarPartidaGuardada() throws RemoteException, ReglaException {
        PartidaGuardada partida = leerPartida();
        if (partida == null) {
            throw new ReglaException("No hay ninguna partida guardada.");
        }
        if (this.juegoIniciado) {
            throw new ReglaException("La partida ya ha comenzado.");
        }
        if (!jugadores.stream().allMatch(j -> partida.getNombres().contains(j.getNombre()))) {
            throw new ReglaException("Hay jugadores en la sala que no estaban en esa partida.");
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

    //----- ACCIONES DEL TURNO -----
    @Override
    public synchronized Carta robarDelMazo(int indiceJugador) throws RemoteException, ReglaException {
        validarTurno(indiceJugador, FaseTurno.ROBAR);
        if (this.mazo.estaVacio()) {
            reciclarPilaDescarte();
        }
        if (this.mazo.estaVacio()) {
            throw new ReglaException("No quedan cartas en el mazo, robá del pozo.");
        }
        return recibirCartaRobada(this.mazo.sacarCarta());
    }

    @Override
    public synchronized Carta robarDelPozo(int indiceJugador) throws RemoteException, ReglaException {
        validarTurno(indiceJugador, FaseTurno.ROBAR);
        if (this.pilaDescarte.isEmpty()) {
            throw new ReglaException("El pozo está vacío, robá del mazo.");
        }
        return recibirCartaRobada(this.pilaDescarte.removeLast());
    }

    @Override
    public synchronized void bajarJugada(int indiceJugador, ArrayList<Integer> indices)
            throws RemoteException, ReglaException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();

        if (new HashSet<>(indices).size() != indices.size()) {
            throw new ReglaException("No se puede usar dos veces la misma carta.");
        }
        ArrayList<Carta> cartasElegidas = new ArrayList<>();
        for (int indice : indices) {
            Carta carta = actual.getCartaEnMano(indice);
            if (carta == null) {
                throw new ReglaException("No tenés una carta en la posición " + (indice + 1) + ".");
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
            throws RemoteException, ReglaException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();
        List<Jugada> jugadasEnMesa = getAllJugadasEnMesa();

        if (indiceJugadaGlobal < 0 || indiceJugadaGlobal >= jugadasEnMesa.size()) {
            throw new ReglaException("Esa jugada no existe.");
        }
        Carta carta = actual.getCartaEnMano(indiceCartaMano);
        if (carta == null) {
            throw new ReglaException("No tenés una carta en esa posición.");
        }
        if (!jugadasEnMesa.get(indiceJugadaGlobal).intentarEnganchar(carta)) {
            throw new ReglaException("La carta no cumple la secuencia o el palo de esa jugada.");
        }
        actual.getMano().remove(carta);

        terminarJugada(actual);
    }

    @Override
    public synchronized void descartar(int indiceJugador, int indiceCarta)
            throws RemoteException, ReglaException {
        validarTurno(indiceJugador, FaseTurno.JUGAR);
        Jugador actual = getJugadorActual();

        Carta cartaDescartada = actual.descartarCarta(indiceCarta);
        if (cartaDescartada == null) {
            throw new ReglaException("No tenés una carta en esa posición.");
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
            iniciarRonda();
        } else {
            restaurarPartida();
        }
    }

    /** Deja jugadores, cartas y turno como estaban al guardar. */
    private void restaurarPartida() throws RemoteException {
        // Se respeta el orden de turnos guardado, aunque hayan entrado en otro orden
        this.jugadores.clear();
        this.jugadores.addAll(partidaARetomar.jugadores);
        this.mazo = partidaARetomar.mazo;
        this.pilaDescarte.clear();
        this.pilaDescarte.addAll(partidaARetomar.pilaDescarte);
        this.modalidad = partidaARetomar.modalidad;
        this.puntajeLimite = partidaARetomar.puntajeLimite;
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
        this.pilaDescarte.add(this.mazo.sacarCarta());

        comenzarTurno(0);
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

    private void validarTurno(int indiceJugador, FaseTurno faseRequerida) throws ReglaException {
        if (!this.juegoIniciado || this.juegoTerminado) {
            throw new ReglaException("No hay una partida en curso.");
        }
        if (indiceJugador != this.indiceJugadorActual) {
            throw new ReglaException("No es tu turno.");
        }
        if (this.faseTurno != faseRequerida) {
            throw new ReglaException(faseRequerida == FaseTurno.ROBAR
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

    private Jugada crearJugada(ArrayList<Carta> cartas) throws ReglaException {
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
        throw new ReglaException("Esas cartas no forman una escalera ni una pierna.");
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
                indiceJugadorActual, modalidad, puntajeLimite);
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
