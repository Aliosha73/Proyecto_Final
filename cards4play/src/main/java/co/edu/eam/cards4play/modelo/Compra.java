package co.edu.eam.cards4play.modelo;

import co.edu.eam.cards4play.excepciones.SolicitudInvalidaException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class Compra {
    private String id;
    private Cliente cliente;
    private List<Producto> productos;
    private List<Double> preciosCop; // precio en COP de cada producto EN EL MOMENTO de la compra
    private LocalDateTime fecha;
    private double total;            // en COP: suma de preciosCop
    private FuenteTasa fuenteTasa;

    /** Los productos ya deben tener su precioCop calculado antes de comprar. */
    public Compra(Cliente cliente, List<Producto> productos, FuenteTasa fuenteTasa) {
        if (productos == null || productos.isEmpty()) {
            throw new SolicitudInvalidaException("La compra debe incluir al menos un producto");
        }
        this.id = UUID.randomUUID().toString();
        this.cliente = cliente;
        this.productos = new ArrayList<>(productos);
        this.preciosCop = new ArrayList<>();
        for (Producto p : this.productos) {
            this.preciosCop.add(p.getPrecioCop()); // se "congela" el precio
        }
        this.fecha = LocalDateTime.now();
        this.fuenteTasa = fuenteTasa;
        this.total = calcularTotal();
    }

    /** Solo lo usa la persistencia: reconstruye una compra guardada en el JSON. */
    public Compra(String id, Cliente cliente, List<Producto> productos, List<Double> preciosCop,
                  LocalDateTime fecha, FuenteTasa fuenteTasa) {
        this.id = id;
        this.cliente = cliente;
        this.productos = new ArrayList<>(productos);
        this.preciosCop = new ArrayList<>(preciosCop);
        this.fecha = fecha;
        this.fuenteTasa = fuenteTasa;
        this.total = calcularTotal();
    }

    public double calcularTotal() {
        double suma = 0;
        for (double precio : preciosCop) {
            suma += precio;
        }
        return Math.round(suma * 100.0) / 100.0;
    }

    public String getId() { return id; }
    public Cliente getCliente() { return cliente; }
    public List<Producto> getProductos() { return Collections.unmodifiableList(productos); }
    public List<Double> getPreciosCop() { return Collections.unmodifiableList(preciosCop); }
    public LocalDateTime getFecha() { return fecha; }
    public double getTotal() { return total; }
    public FuenteTasa getFuenteTasa() { return fuenteTasa; }
}
