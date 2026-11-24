package co.edu.eam.cards4play.repositorio;

import co.edu.eam.cards4play.modelo.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Guarda en memoria todos los objetos del sistema y los persiste en JSON.
 * Hay UNA sola instancia de cada objeto (así "el booster del cliente" y
 * "el booster del inventario" son realmente el mismo).
 */
public class RepositorioDatos {
    private final List<Usuario> usuarios = new ArrayList<>();
    private final List<Producto> productos = new ArrayList<>();
    private final List<Torneo> torneos = new ArrayList<>();
    private final List<Compra> compras = new ArrayList<>();
    private final PersistenciaJson persistencia;

    public RepositorioDatos(PersistenciaJson persistencia) {
        this.persistencia = persistencia;
        persistencia.cargar(this); // si ya hay datos guardados, los carga
    }

    /** Guarda todo en el archivo JSON. Se llama después de cada cambio. */
    public void guardar() {
        persistencia.guardar(this);
    }

    // ---------------- Usuarios

    public List<Usuario> getUsuarios() { return Collections.unmodifiableList(usuarios); }

    public void agregarUsuario(Usuario usuario) { usuarios.add(usuario); }

    public boolean hayAdmin() {
        for (Usuario u : usuarios) {
            if (u.esAdmin()) {
                return true;
            }
        }
        return false;
    }

    public Optional<Usuario> buscarUsuarioPorNombre(String nombreUsuario) {
        for (Usuario u : usuarios) {
            if (u.getNombreUsuario().equalsIgnoreCase(nombreUsuario)) {
                return Optional.of(u);
            }
        }
        return Optional.empty();
    }

    public Optional<Cliente> buscarClientePorId(String id) {
        for (Usuario u : usuarios) {
            if (u instanceof Cliente c && c.getId().equals(id)) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    public List<Cliente> listarClientes() {
        List<Cliente> clientes = new ArrayList<>();
        for (Usuario u : usuarios) {
            if (u instanceof Cliente c) {
                clientes.add(c);
            }
        }
        return clientes;
    }

    // ---------------- Productos

    public List<Producto> getProductos() { return Collections.unmodifiableList(productos); }

    public void agregarProducto(Producto producto) { productos.add(producto); }

    public Optional<Producto> buscarProductoPorId(String id) {
        for (Producto p : productos) {
            if (p.getId().equals(id)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    /** Lista los productos de un tipo: listarProductos(Carta.class), listarProductos(Booster.class)... */
    public <T extends Producto> List<T> listarProductos(Class<T> clase) {
        List<T> resultado = new ArrayList<>();
        for (Producto p : productos) {
            if (clase.isInstance(p)) {
                resultado.add(clase.cast(p));
            }
        }
        return resultado;
    }

    public List<Carta> listarCartasPorRareza(Rareza rareza) {
        List<Carta> resultado = new ArrayList<>();
        for (Carta c : listarProductos(Carta.class)) {
            if (c.getRareza() == rareza) {
                resultado.add(c);
            }
        }
        return resultado;
    }

    // ---------------- Torneos

    public List<Torneo> getTorneos() { return Collections.unmodifiableList(torneos); }

    public void agregarTorneo(Torneo torneo) { torneos.add(torneo); }

    public Optional<Torneo> buscarTorneoPorId(String id) {
        for (Torneo t : torneos) {
            if (t.getId().equals(id)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    // ---------------- Compras

    public List<Compra> getCompras() { return Collections.unmodifiableList(compras); }

    public void agregarCompra(Compra compra) { compras.add(compra); }

    public List<Compra> listarComprasDe(String clienteId) {
        List<Compra> resultado = new ArrayList<>();
        for (Compra c : compras) {
            if (c.getCliente().getId().equals(clienteId)) {
                resultado.add(c);
            }
        }
        return resultado;
    }
}
