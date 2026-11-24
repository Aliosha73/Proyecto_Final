package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.excepciones.AccesoDenegadoException;
import co.edu.eam.cards4play.excepciones.ConflictoException;
import co.edu.eam.cards4play.excepciones.RecursoNoEncontradoException;
import co.edu.eam.cards4play.excepciones.SolicitudInvalidaException;
import co.edu.eam.cards4play.modelo.*;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;

import java.util.ArrayList;
import java.util.List;

/** Compras de los clientes e historial. */
public class CompraService {
    private final RepositorioDatos repo;
    private final AuthService auth;

    public CompraService(RepositorioDatos repo, AuthService auth) {
        this.repo = repo;
        this.auth = auth;
    }

    /** Un cliente compra uno o varios productos. Primero se valida todo y después se compra. */
    public Compra comprar(Usuario quien, List<String> idsProductos, TasaCambio tasa) {
        Cliente cliente = auth.exigirCliente(quien);
        if (idsProductos == null || idsProductos.isEmpty()) {
            throw new SolicitudInvalidaException("Debe indicar al menos un producto");
        }
        synchronized (repo) {
            // 1. Validar
            List<Producto> productos = new ArrayList<>();
            for (String id : idsProductos) {
                Producto producto = repo.buscarProductoPorId(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("El producto " + id + " no existe"));
                if (producto instanceof Booster && productos.contains(producto)) {
                    throw new SolicitudInvalidaException("El booster " + id + " está repetido en la compra");
                }
                if (!producto.estaDisponible()) {
                    throw new ConflictoException("El producto " + producto.getNombre() + " ya no está disponible");
                }
                productos.add(producto);
            }
            // 2. Calcular precios en COP con la tasa actual y crear la compra
            for (Producto p : productos) {
                p.convertirPrecio(tasa.getValor());
            }
            Compra compra = new Compra(cliente, productos, tasa.getFuente());
            // 3. Pasar los productos al inventario del cliente (los boosters quedan vendidos)
            for (Producto p : productos) {
                cliente.comprar(p);
            }
            repo.agregarCompra(compra);
            repo.guardar();
            return compra;
        }
    }

    /** Historial del cliente que hace la petición. */
    public List<Compra> historialPropio(Usuario quien) {
        Cliente cliente = auth.exigirCliente(quien);
        return repo.listarComprasDe(cliente.getId());
    }

    /** Historial de un cliente: lo puede ver el administrador o el mismo cliente. */
    public List<Compra> historialDe(Usuario quien, String clienteId) {
        if (!quien.esAdmin() && !quien.getId().equals(clienteId)) {
            throw new AccesoDenegadoException("No puedes ver el historial de otro cliente");
        }
        auth.buscarCliente(clienteId); // 404 si no existe
        return repo.listarComprasDe(clienteId);
    }
}