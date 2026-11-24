package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.excepciones.RecursoNoEncontradoException;
import co.edu.eam.cards4play.excepciones.SolicitudInvalidaException;
import co.edu.eam.cards4play.modelo.*;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;

import java.util.List;

/** Registro y consulta de cartas, productos sellados y accesorios. */
public class InventarioService {
    private final RepositorioDatos repo;
    private final AuthService auth;

    public InventarioService(RepositorioDatos repo, AuthService auth) {
        this.repo = repo;
        this.auth = auth;
    }

    public Carta crearCarta(Usuario quien, String nombre, String codigoRareza, double precioUsd, TasaCambio tasa) {
        auth.exigirAdmin(quien);
        Rareza rareza = Rareza.desdeCodigo(codigoRareza);
        if (rareza == null) {
            throw new SolicitudInvalidaException("Rareza inválida. Use N, UC, R, SR o UR");
        }
        synchronized (repo) {
            Carta carta = new Carta(nombre, rareza, precioUsd);
            carta.convertirPrecio(tasa.getValor());
            repo.agregarProducto(carta);
            repo.guardar();
            return carta;
        }
    }

    public ProductoSellado crearSellado(Usuario quien, String nombre, double precioUsd, TasaCambio tasa) {
        auth.exigirAdmin(quien);
        synchronized (repo) {
            ProductoSellado sellado = new ProductoSellado(nombre, precioUsd);
            sellado.convertirPrecio(tasa.getValor());
            repo.agregarProducto(sellado);
            repo.guardar();
            return sellado;
        }
    }

    public Accesorio crearAccesorio(Usuario quien, String nombre, double precioUsd, TasaCambio tasa) {
        auth.exigirAdmin(quien);
        synchronized (repo) {
            Accesorio accesorio = new Accesorio(nombre, precioUsd);
            accesorio.convertirPrecio(tasa.getValor());
            repo.agregarProducto(accesorio);
            repo.guardar();
            return accesorio;
        }
    }

    public List<Carta> listarCartas(TasaCambio tasa) {
        return convertir(repo.listarProductos(Carta.class), tasa);
    }

    public List<ProductoSellado> listarSellados(TasaCambio tasa) {
        return convertir(repo.listarProductos(ProductoSellado.class), tasa);
    }

    public List<Accesorio> listarAccesorios(TasaCambio tasa) {
        return convertir(repo.listarProductos(Accesorio.class), tasa);
    }

    /** Cambia el nombre y el precio de cualquier producto (carta, sellado, accesorio o booster). */
    public Producto actualizar(Usuario quien, String id, String nombre, double precioUsd, TasaCambio tasa) {
        auth.exigirAdmin(quien);
        synchronized (repo) {
            Producto producto = buscarProducto(id);
            producto.actualizar(nombre, precioUsd);
            producto.convertirPrecio(tasa.getValor());
            repo.guardar();
            return producto;
        }
    }

    public Producto buscarProducto(String id) {
        return repo.buscarProductoPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto " + id + " no existe"));
    }

    /** Calcula el precio en COP de cada producto con la tasa dada. */
    private <T extends Producto> List<T> convertir(List<T> productos, TasaCambio tasa) {
        synchronized (repo) {
            for (T p : productos) {
                p.convertirPrecio(tasa.getValor());
            }
        }
        return productos;
    }
}