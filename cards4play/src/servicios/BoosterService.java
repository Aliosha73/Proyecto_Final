package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.excepciones.ConflictoException;
import co.edu.eam.cards4play.excepciones.RecursoNoEncontradoException;
import co.edu.eam.cards4play.modelo.*;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Creación, consulta y apertura de boosters. */
public class BoosterService {
    private final RepositorioDatos repo;
    private final AuthService auth;
    private final Random random;

    public BoosterService(RepositorioDatos repo, AuthService auth) {
        this(repo, auth, new Random());
    }

    public BoosterService(RepositorioDatos repo, AuthService auth, Random random) {
        this.repo = repo;
        this.auth = auth;
        this.random = random;
    }

    /** Crea un booster y le asigna 10 cartas según las probabilidades de rareza. */
    public Booster crear(Usuario quien, String nombre, double precioUsd, TasaCambio tasa) {
        auth.exigirAdmin(quien);
        synchronized (repo) {
            if (repo.listarProductos(Carta.class).isEmpty()) {
                throw new ConflictoException("No hay cartas registradas: no se puede crear el booster");
            }
            Booster booster = new Booster(nombre, precioUsd);

            List<Carta> elegidas = new ArrayList<>();
            for (int i = 0; i < Booster.TAMANO; i++) {
                Rareza sorteada = Rareza.sortear(random);
                elegidas.add(elegirCarta(sorteada));
            }
            garantizarCartaRara(elegidas); // bonificación

            booster.asignarCartas(elegidas);
            booster.convertirPrecio(tasa.getValor());
            repo.agregarProducto(booster);
            repo.guardar();
            return booster;
        }
    }

    /** Elige una carta al azar de la rareza sorteada (o de la más cercana si no hay). */
    private Carta elegirCarta(Rareza sorteada) {
        Rareza usada = buscarRarezaConCartas(sorteada);
        List<Carta> candidatas = repo.listarCartasPorRareza(usada);
        return candidatas.get(random.nextInt(candidatas.size()));
    }

    /**
     * Regla de respaldo: si no hay cartas de la rareza sorteada se toma la inferior más cercana
     * que tenga cartas; si no hay ninguna inferior, la superior más cercana.
     */
    private Rareza buscarRarezaConCartas(Rareza sorteada) {
        if (hayCartas(sorteada)) {
            return sorteada;
        }
        Rareza r = sorteada.inferior();
        while (r != null) {
            if (hayCartas(r)) {
                return r;
            }
            r = r.inferior();
        }
        r = sorteada.superior();
        while (r != null) {
            if (hayCartas(r)) {
                return r;
            }
            r = r.superior();
        }
        throw new ConflictoException("No hay cartas registradas");
    }

    private boolean hayCartas(Rareza rareza) {
        return !repo.listarCartasPorRareza(rareza).isEmpty();
    }

    private boolean esRaroOSuperior(Rareza rareza) {
        return rareza.ordinal() >= Rareza.R.ordinal();
    }

    /**
     * Bonificación: si ninguna de las 10 cartas es R, SR o UR, la última se cambia por una de esas
     * rarezas. Las otras 9 cartas no se tocan, así que sus probabilidades no cambian.
     */
    private void garantizarCartaRara(List<Carta> elegidas) {
        for (Carta c : elegidas) {
            if (esRaroOSuperior(c.getRareza())) {
                return;
            }
        }
        boolean hayRaras = false;
        for (Rareza r : Rareza.values()) {
            if (esRaroOSuperior(r) && hayCartas(r)) {
                hayRaras = true;
            }
        }
        if (!hayRaras) {
            return; // no hay cartas R o superiores registradas
        }
        // Se sortea con la tabla de probabilidades hasta que salga una rareza R o superior con cartas
        Rareza sorteada = Rareza.sortear(random);
        while (!esRaroOSuperior(sorteada) || !hayCartas(sorteada)) {
            sorteada = Rareza.sortear(random);
        }
        List<Carta> candidatas = repo.listarCartasPorRareza(sorteada);
        elegidas.set(elegidas.size() - 1, candidatas.get(random.nextInt(candidatas.size())));
    }

    /** Boosters que todavía no se han vendido (sin mostrar sus cartas). */
    public List<Booster> listarDisponibles(TasaCambio tasa) {
        List<Booster> disponibles = new ArrayList<>();
        synchronized (repo) {
            for (Booster b : repo.listarProductos(Booster.class)) {
                if (b.estaDisponible()) {
                    b.convertirPrecio(tasa.getValor());
                    disponibles.add(b);
                }
            }
        }
        return disponibles;
    }

    /**
     * Abre un booster: 404 si no existe, 403 si no es del cliente, 409 si ya fue abierto.
     * (Se busca primero en el repositorio para diferenciar "no existe" de "es de otro".)
     */
    public List<Carta> abrir(Usuario quien, String idBooster) {
        Cliente cliente = auth.exigirCliente(quien);
        synchronized (repo) {
            Producto producto = repo.buscarProductoPorId(idBooster)
                    .orElseThrow(() -> new RecursoNoEncontradoException("El booster " + idBooster + " no existe"));
            if (!(producto instanceof Booster booster)) {
                throw new RecursoNoEncontradoException("El booster " + idBooster + " no existe");
            }
            List<Carta> cartas = booster.abrir(cliente);
            repo.guardar();
            return cartas;
        }
    }
}
