package model.entity;

import enums.EstadoCasilla;
import enums.EstadoNave;
import enums.Orientacion;
import enums.ResultadoDisparo;
import enums.TipoNave;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import model.valueObject.Casilla;
import model.valueObject.ConteoNaves;
import model.valueObject.ResumenFlota;

/**
 * Tablero de un jugador: sus casillas y las naves colocadas en él. Aplica las
 * reglas de colocación y de disparo.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class Tablero {

    private final int filas;
    private final int columnas;
    private boolean confirmado;
    private final Casilla[][] casillas;
    private final List<Nave> naves;

    public Tablero(int filas, int columnas) {
        this.filas = filas;
        this.columnas = columnas;
        this.confirmado = false;
        this.casillas = new Casilla[filas][columnas];
        this.naves = new ArrayList<>();
        inicializarCasillas();
    }

    private void inicializarCasillas() {
        for (int f = 0; f < filas; f++) {
            for (int c = 0; c < columnas; c++) {
                casillas[f][c] = new Casilla(f, c);
            }
        }
    }

    /**
     * Coloca una nave a partir de la casilla indicada, según su tamaño y
     * orientación. Solo la coloca si todas sus casillas están dentro del
     * tablero y ninguna queda junto a otra nave.
     *
     * @param nave nave a colocar
     * @param filaInicio fila de inicio
     * @param colInicio columna de inicio
     * @return {@code true} si se colocó; {@code false} si la posición no es
     * válida, la nave ya estaba colocada o el tablero está confirmado
     */
    public boolean colocarNave(Nave nave, int filaInicio, int colInicio) {
        if (confirmado || nave.isColocada()) {
            return false;
        }
        int tamanio = nave.getTipo().getTamano();
        List<Casilla> casillasAOcupar = new ArrayList<>();

        for (int i = 0; i < tamanio; i++) {
            int f = (nave.getOrientacion() == Orientacion.VERTICAL) ? filaInicio + i : filaInicio;
            int c = (nave.getOrientacion() == Orientacion.HORIZONTAL) ? colInicio + i : colInicio;

            if (!validarRango(f, c) || tieneNaveAdyacente(f, c)) {
                return false;
            }
            casillasAOcupar.add(obtenerCasilla(f, c));
        }

        for (Casilla c : casillasAOcupar) {
            nave.agregarCasilla(c);
        }
        nave.setColocada(true);
        this.naves.add(nave);
        return true;
    }

    /**
     * Indica si la casilla o alguna de sus 8 vecinas está ocupada por una nave.
     *
     * @param fila fila de la casilla
     * @param columna columna de la casilla
     * @return {@code true} si hay una nave en la casilla o junto a ella
     */
    public boolean tieneNaveAdyacente(int fila, int columna) {
        for (int df = -1; df <= 1; df++) {
            for (int dc = -1; dc <= 1; dc++) {
                Casilla vecina = obtenerCasilla(fila + df, columna + dc);
                if (vecina == null) {
                    continue;
                }
                for (Nave n : naves) {
                    if (n.ocupaCasilla(vecina)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Quita una nave del tablero para que pueda colocarse de nuevo.
     *
     * @param nave nave a retirar
     * @return {@code true} si se retiró; {@code false} si no estaba en el
     * tablero o el tablero está confirmado
     */
    public boolean retirarNave(Nave nave) {
        if (confirmado || !naves.contains(nave)) {
            return false;
        }
        List<Casilla> casillas = new ArrayList<>(nave.getCasillas());
        liberarCasillas(casillas);
        nave.limpiarCasillas();
        nave.setColocada(false);
        return true;
    }

    /**
     * Quita del tablero la nave que ocupa esas casillas y las deja libres.
     *
     * @param casillas casillas a liberar
     */
    private void liberarCasillas(List<Casilla> casillas) {
        naves.removeIf(n -> n.getCasillasOcupadas().stream().anyMatch(casillas::contains));
        for (Casilla c : casillas) {
            c.cambiarEstado(EstadoCasilla.SIN_DISPARAR);
        }
    }

    /**
     * Indica si toda la flota reglamentaria ya está colocada.
     *
     * @return {@code true} si las 11 naves están en el tablero
     */
    public boolean todasNavesColocadas() {
        return naves.size() == TipoNave.flotaReglamentaria().size()
                && naves.stream().allMatch(Nave::isColocada);
    }

    public Casilla obtenerCasilla(int fila, int columna) {
        return validarRango(fila, columna) ? casillas[fila][columna] : null;
    }

    public boolean validarRango(int fila, int columna) {
        return fila >= 0 && fila < filas && columna >= 0 && columna < columnas;
    }

    public boolean validarDisparo(int fila, int columna) {
        if (!validarRango(fila, columna)) {
            return false;
        }
        return obtenerCasilla(fila, columna).obtenerEstado() == EstadoCasilla.SIN_DISPARAR;
    }

    public ResultadoDisparo verificarImpacto(int fila, int columna) {
        Casilla casilla = obtenerCasilla(fila, columna);
        for (Nave nave : naves) {
            if (nave.ocupaCasilla(casilla)) {
                casilla.cambiarEstado(EstadoCasilla.IMPACTADA);
                boolean hundida = nave.recibirDisparo();
                if (hundida) {
                    for (Casilla c : nave.getCasillasOcupadas()) {
                        c.cambiarEstado(EstadoCasilla.HUNDIDA);
                    }
                    return ResultadoDisparo.HUNDIDA;
                }
                return ResultadoDisparo.IMPACTO;
            }
        }
        casilla.cambiarEstado(EstadoCasilla.AGUA);
        return ResultadoDisparo.AGUA;
    }

    public List<Casilla> obtenerCasillasNaveEn(int fila, int columna) {
        Casilla casilla = obtenerCasilla(fila, columna);
        for (Nave nave : naves) {
            if (nave.ocupaCasilla(casilla)) {
                return nave.getCasillasOcupadas();
            }
        }
        return Collections.emptyList();
    }

    public boolean todasNavesHundidas() {
        return !naves.isEmpty() && naves.stream().allMatch(Nave::estaHundida);
    }

    public ResumenFlota resumirFlota() {
        Map<TipoNave, ConteoNaves> datos = new EnumMap<>(TipoNave.class);
        for (TipoNave tipo : TipoNave.values()) {
            datos.put(tipo, new ConteoNaves(
                    contar(tipo, EstadoNave.SIN_DAÑOS),
                    contar(tipo, EstadoNave.DAÑADA),
                    contar(tipo, EstadoNave.HUNDIDA)));
        }
        return new ResumenFlota(datos);
    }

    private int contar(TipoNave tipo, EstadoNave estado) {
        return (int) naves.stream().filter(n -> n.getTipo() == tipo && n.getEstado() == estado).count();
    }

    public void agregarNave(Nave nave) {
        naves.add(nave);
    }

    public int getFilas() {
        return filas;
    }

    public int getColumnas() {
        return columnas;
    }

    public boolean isConfirmado() {
        return confirmado;
    }

    public void setConfirmado(boolean confirmado) {
        this.confirmado = confirmado;
    }

    public List<Nave> getNaves() {
        return naves;
    }
}
