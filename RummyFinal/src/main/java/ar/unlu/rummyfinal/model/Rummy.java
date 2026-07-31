package ar.unlu.rummyfinal.model;

import ar.unlu.rummyfinal.observer.Observable;
import ar.edu.unlu.rmimvc.observer.ObservableRemoto;

import java.io.Serializable;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Rummy extends ObservableRemoto implements IRummy, Serializable {
    private final List<Jugador> jugadores;
    private ArrayList<Carta> pilaDescarte;
    private static Rummy instancia;
    private Mazo mazo;
    private int indiceJugadorActual;
    private Jugador ganador;
    private boolean juegoTerminado = false;
    private Modalidad modalidad;
    private int puntajeLimite;

    public Rummy() {
        this.jugadores = new ArrayList<>();
        this.mazo = new Mazo();
        this.pilaDescarte = new ArrayList<>();
        this.indiceJugadorActual = 0;
        this.ganador = null;
    }

    public static IRummy getInstancia() throws RemoteException {
        if (instancia == null){
            instancia = new Rummy();
        }
        return instancia;
    }

    public void agregarJugador(String nombreJugador) throws RemoteException {
        // 1. Validaciones: solo se puede unir si el juego AÚN no empezó
        if (!this.juegoTerminado && !this.jugadores.isEmpty()) {
            throw new RemoteException("La partida ya ha comenzado, no puedes unirte ahora.");
        }
        if (jugadores.size() >= 4) {
            throw new RemoteException("La sala está llena.");
        }

        // 2. Crear y agregar el jugador
        Jugador nuevoJugador = new Jugador(nombreJugador);
        jugadores.add(nuevoJugador);

        // 3. Notificar a las vistas que alguien entró (para que actualicen la pantalla)
        notificarObservadores(Evento.NUEVO_JUGADOR_CONECTADO);
    }

    //----- LOGICA DE INICIO/FIN PARTIDA -----

    @Override
    public void configurarPartida(Modalidad modo, int limitePuntos) throws RemoteException {
        this.modalidad = modo;
        this.puntajeLimite = limitePuntos;
        this.juegoTerminado = false;
        iniciarRonda();
    }

    @Override
    public void iniciarRonda() throws RemoteException {
        this.mazo = new Mazo(); // Mazo nuevo y fresco
        this.pilaDescarte.clear();
        this.indiceJugadorActual = 0;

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

        notificarObservadores(Evento.INICIO_PARTIDA);
    }

    @Override
    public void procesarCorte(Jugador cortador) throws RemoteException {
        // 1. Calcular y sumar puntos de los perdedores (cartas en mano)
        for (Jugador j : this.jugadores) {
            if (!j.equals(cortador)) {
                j.sumarPuntos(j.calcularPuntosEnMano());
            }
        }

        // 2. Detectar RUMMY: el cortador bajó TODO de una vez (nunca había bajado antes)
        boolean esRummy = !cortador.haBajadoEnTurnosAnteriores() && cortador.sinCartas();
        if (esRummy) {
            notificarObservadores(Evento.RUMMY_DETECTADO);
            // Penalización: doblar los puntos de cada perdedor en esta ronda
            for (Jugador j : this.jugadores) {
                if (!j.equals(cortador)) {
                    j.sumarPuntos(j.calcularPuntosEnMano()); // suma otra vez = x2
                }
            }
        }

        // 3. Verificar si el juego terminó según la modalidad
        notificarObservadores(Evento.FIN_DE_RONDA);
        verificarLimiteDePuntos();
    }

    @Override
    public void verificarLimiteDePuntos() throws RemoteException {
        // Modalidad EXPRES: termina siempre al finalizar la primera ronda
        if (this.modalidad == Modalidad.EXPRES) {
            this.ganador = getJugadorConMenosPuntos();
            this.juegoTerminado = true;
            notificarObservadores(Evento.JUEGO_TERMINADO);
            return;
        }

        // Modalidad PUNTOS: termina cuando algún jugador supera el límite
        if (this.modalidad == Modalidad.PUNTOS) {
            for (Jugador j : this.jugadores) {
                if (j.getPuntajeAcumulado() >= this.puntajeLimite) {
                    // Quien menos puntos tenga en ese momento es el ganador
                    this.ganador = getJugadorConMenosPuntos();
                    this.juegoTerminado = true;
                    notificarObservadores(Evento.JUEGO_TERMINADO);
                    return;
                }
            }
        }

        // Si no terminó, iniciar una nueva ronda
        iniciarRonda();
    }

    //----- LOGICA DE TURNO -----
    @Override
    public void siguienteTurno() throws RemoteException {
        avanzarTurno();
        notificarObservadores(Evento.TURNO_CAMBIADO);
    }

    @Override
    public void avanzarTurno() throws RemoteException {
        // Avanza al siguiente jugador de forma circular
        this.indiceJugadorActual = (this.indiceJugadorActual + 1) % this.jugadores.size();
    }

    @Override
    public void reciclarPilaDescarte() throws RemoteException {

    }

    //----- LOGICA DE ROBAR DEL POZO/MAZO -----
    @Override
    public Carta robarDelMazo() throws RemoteException {
        if (this.mazo.estaVacio()) {
            reciclarPilaDescarte(); //pregunta si le quedan cartas
        }

        if (this.mazo.estaVacio()) {
            return null;
        }

        Carta carta = this.mazo.sacarCarta();
        Jugador actual = this.jugadores.get(this.indiceJugadorActual);
        actual.addCarta(carta);

        notificarObservadores(Evento.CARTA_ROBADA);

        return carta;
    }

    @Override
    public Carta robarDelPozo() throws RemoteException {
        if (this.pilaDescarte.isEmpty()) return null;

        Carta carta = this.pilaDescarte.removeLast();
        this.jugadores.get(this.indiceJugadorActual).addCarta(carta);

        notificarObservadores(Evento.CARTA_ROBADA);
        return carta;
    }

    //----- LOGICA DE BAJAR, DESCARTAR Y ENGANCHAR -----
    @Override
    public boolean bajarJugada(ArrayList<Integer> indices) throws RemoteException {
        Jugador jugadorActual = getJugadorEnTurno();
        ArrayList<Carta> mano = jugadorActual.getMano();
        ArrayList<Carta> cartasParaJugada = new ArrayList<>();
        ArrayList<Integer> indicesUsados = new ArrayList<>(); //para evitar duplicados

        //acá tendria que considerar poner la lógica de no repetir indices

        for (int indice : indices) {
            if (indice < 0 || indice >= mano.size() || indicesUsados.contains(indice)) {
                return false;
            }
            cartasParaJugada.add(mano.get(indice));
            indicesUsados.add(indice);
        }

        // 1. Intentamos ver si es una Escalera
        Jugada posibleJugada = null;
        Pierna intentoEscalera = new Pierna();
        intentoEscalera.setCartas(new ArrayList<>(cartasParaJugada)); // Copia para no afectar referencias
        if (intentoEscalera.esValida()) {
            posibleJugada = intentoEscalera;
        }
        else {
            // 2. Si no es escalera, intentamos ver si es Pierna
            Escalera intentoPierna = new Escalera();
            intentoPierna.setCartas(new ArrayList<>(cartasParaJugada));
            if (intentoPierna.esValida()) {
                posibleJugada = intentoPierna;
            }
        }

        // 3. Si encontramos alguna válida, procedemos
        if (posibleJugada != null) {
            // Lógica de remover cartas de la mano (Tu lógica original estaba bien aquí)
            for (int i = indices.size() - 1; i >= 0; i--) {
                jugadorActual.descartarCarta(indices.get(i));
                // Ojo: verifica que tu método descartarCarta use el índice correctamente
            }

            // Agregamos la jugada YA creada (que es Escalera o Pierna)
            jugadorActual.addJugadaBajada(posibleJugada);

            // Es importante agregarla también a la lista global de jugadas en mesa si la tienes
            this.getAllJugadasEnMesa().add(posibleJugada);

            notificarObservadores(Evento.JUGADA_BAJADA);
            return true;
        }

        return false; // No formaba ni escalera ni pierna
    }

    @Override
    public boolean descartar(int indice) throws RemoteException{
        Jugador actual = this.jugadores.get(this.indiceJugadorActual);
        Carta cartaDescartada = actual.descartarCarta(indice);
        if (cartaDescartada == null) return false;

        notificarObservadores(Evento.CARTA_DESCARTADA);
        this.pilaDescarte.add(cartaDescartada);

        if (actual.getCantidadCartas() == 0) {
            procesarCorte(actual);
        } else {
            if (!actual.getJugadasBajadas().isEmpty()) {
                actual.marcarQueYaBajoCartas();
            }
            siguienteTurno();
        }

        return true;
    }

    @Override
    public boolean engancharCarta(int indiceJugadaGlobal, int indiceCartaMano) throws RemoteException {
        Jugador actual = getJugadorActual();
        List<Jugada> jugadasEnMesa = getAllJugadasEnMesa();

        if (indiceJugadaGlobal < 0 || indiceJugadaGlobal >= jugadasEnMesa.size()) return false; //valida indices

        Carta cartaAEnganchar = actual.getCartaEnMano(indiceCartaMano);
        if (cartaAEnganchar == null) return false;

        Jugada jugadaObjetivo = jugadasEnMesa.get(indiceJugadaGlobal);

        if (jugadaObjetivo.intentarEnganchar(cartaAEnganchar)) {
            actual.getMano().remove(cartaAEnganchar);

            if (actual.getCantidadCartas() == 0) {
                procesarCorte(actual);
            } else {
                notificarObservadores(Evento.JUGADA_BAJADA);
            }
            return true;
        }

        return false;
    }

    //SETTERS Y GETTERS
    @Override
    public void setGanador(Jugador ganador) throws RemoteException {
        this.ganador = ganador;
    }

    @Override
    public Jugador getJugadorEnTurno() throws RemoteException {
        if (jugadores.isEmpty()) {
            return null;
        }
        return this.jugadores.get(this.indiceJugadorActual);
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
    public Jugador getJugadorConMenosPuntos() throws RemoteException {
        return this.jugadores.stream()
                .min(Comparator.comparingInt(Jugador::getPuntajeAcumulado))
                .orElse(null);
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
    public int getCantidadCartasMazo() throws RemoteException {
        return mazo.getCantidadCartas();
    }

    @Override
    public boolean isJuegoTerminado() throws RemoteException {
        return juegoTerminado;
    }

    //@Override
    /* public void agregarObservador(Observador o){
        observadores.add(o);
    } */

    /*public void quitarObservador(Observador o){
        observadores.remove(o);
    }*/

    /*public void notificarObservadores(Evento evento){
        for (Observador observador : observadores) {
            observador.actualizar(evento);
        }
    } */
}
