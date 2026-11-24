package com.facturas.datos;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.Reglas;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ClienteRepositorio {
    private static final String COLUMNAS =
            "id, nombre, razon_social, nif, direccion, codigo_postal, localidad, telefono, email";

    /** @param omitidos filas de la hoja sin nombre o sin NIF */
    public record Importacion(int creados, int actualizados, int omitidos) {
    }

    private final BaseDatos db;

    public ClienteRepositorio(BaseDatos db) {
        this.db = db;
    }

    public List<Cliente> todos() throws SQLException {
        try (Connection conexion = db.conexion()) {
            return todos(conexion);
        }
    }

    public Optional<Cliente> porId(int id) throws SQLException {
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "SELECT " + COLUMNAS + " FROM clientes WHERE id = ?")) {
            sentencia.setInt(1, id);
            try (ResultSet filas = sentencia.executeQuery()) {
                return filas.next() ? Optional.of(leer(filas)) : Optional.empty();
            }
        }
    }

    public int contar() throws SQLException {
        try (Connection conexion = db.conexion();
             Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery("SELECT COUNT(*) FROM clientes")) {
            return filas.next() ? filas.getInt(1) : 0;
        }
    }

    /** Crea el cliente si no tiene id y lo actualiza si lo tiene. Devuelve el cliente con su id. */
    public Cliente guardar(Cliente cliente) throws SQLException {
        try (Connection conexion = db.conexion()) {
            return guardar(conexion, cliente);
        }
    }

    public void eliminar(int id) throws SQLException {
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement("DELETE FROM clientes WHERE id = ?")) {
            sentencia.setInt(1, id);
            sentencia.executeUpdate();
        }
    }

    /**
     * Guarda los clientes leídos de una hoja, todos o ninguno. Un cliente cuyo NIF
     * ya existe (sin contar guiones ni espacios) se actualiza con los datos de la hoja.
     */
    public Importacion importar(List<Cliente> leidos, int omitidos) throws SQLException {
        return db.enTransaccion(conexion -> {
            Map<String, Integer> idPorNif = new HashMap<>();
            for (Cliente existente : todos(conexion)) {
                idPorNif.put(Reglas.normalizarNif(existente.nif()), existente.id());
            }
            int creados = 0;
            int actualizados = 0;
            for (Cliente cliente : leidos) {
                String nif = Reglas.normalizarNif(cliente.nif());
                Integer id = idPorNif.get(nif);
                Cliente guardado = guardar(conexion, cliente.conNif(nif).conId(id == null ? 0 : id));
                if (id == null) {
                    creados++;
                    idPorNif.put(nif, guardado.id());
                } else {
                    actualizados++;
                }
            }
            return new Importacion(creados, actualizados, omitidos);
        });
    }

    private static List<Cliente> todos(Connection conexion) throws SQLException {
        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery("SELECT " + COLUMNAS + " FROM clientes ORDER BY nombre, id")) {
            List<Cliente> clientes = new ArrayList<>();
            while (filas.next()) {
                clientes.add(leer(filas));
            }
            return clientes;
        }
    }

    private static Cliente guardar(Connection conexion, Cliente cliente) throws SQLException {
        boolean nuevo = cliente.id() <= 0;
        String sql = nuevo
                ? "INSERT INTO clientes (nombre, razon_social, nif, direccion, codigo_postal, localidad, telefono, email)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                : "UPDATE clientes SET nombre = ?, razon_social = ?, nif = ?, direccion = ?, codigo_postal = ?,"
                + " localidad = ?, telefono = ?, email = ? WHERE id = ?";
        try (PreparedStatement sentencia = conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setString(1, cliente.nombreComercial());
            sentencia.setString(2, cliente.razonSocial());
            sentencia.setString(3, cliente.nif());
            sentencia.setString(4, cliente.direccion());
            sentencia.setString(5, cliente.codigoPostal());
            sentencia.setString(6, cliente.localidad());
            sentencia.setString(7, cliente.telefono());
            sentencia.setString(8, cliente.email());
            if (!nuevo) {
                sentencia.setInt(9, cliente.id());
            }
            sentencia.executeUpdate();
            if (nuevo) {
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    claves.next();
                    return cliente.conId(claves.getInt(1));
                }
            }
            return cliente;
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DatoRepetido("Ya hay otro cliente con el NIF " + cliente.nif() + ".", e);
        }
    }

    private static Cliente leer(ResultSet fila) throws SQLException {
        return new Cliente(fila.getInt("id"), fila.getString("nombre"), fila.getString("razon_social"),
                fila.getString("nif"), fila.getString("direccion"), fila.getString("codigo_postal"),
                fila.getString("localidad"), fila.getString("telefono"), fila.getString("email"));
    }
}
