package com.facturas.datos;

import com.facturas.dominio.Empresa;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** Los datos de quien factura: una sola fila (la primera, si hubiera más). */
public final class EmpresaRepositorio {
    private final BaseDatos db;

    public EmpresaRepositorio(BaseDatos db) {
        this.db = db;
    }

    public Optional<Empresa> obtener() throws SQLException {
        try (Connection conexion = db.conexion();
             Statement sentencia = conexion.createStatement();
             ResultSet fila = sentencia.executeQuery("SELECT id, nombre, nif, direccion, codigo_postal, localidad,"
                     + " telefono, email, logo_path FROM empresa ORDER BY id LIMIT 1")) {
            if (!fila.next()) {
                return Optional.empty();
            }
            return Optional.of(new Empresa(fila.getInt("id"), fila.getString("nombre"), fila.getString("nif"),
                    fila.getString("direccion"), fila.getString("codigo_postal"), fila.getString("localidad"),
                    fila.getString("telefono"), fila.getString("email"), fila.getString("logo_path")));
        }
    }

    /** Guarda los datos sobre la fila que ya hubiera (o crea la primera). */
    public Empresa guardar(Empresa empresa) throws SQLException {
        int id = empresa.id() > 0 ? empresa.id() : obtener().map(Empresa::id).orElse(0);
        boolean nueva = id <= 0;
        String sql = nueva
                ? "INSERT INTO empresa (nombre, nif, direccion, codigo_postal, localidad, telefono, email, logo_path)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                : "UPDATE empresa SET nombre = ?, nif = ?, direccion = ?, codigo_postal = ?, localidad = ?,"
                + " telefono = ?, email = ?, logo_path = ? WHERE id = ?";
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setString(1, empresa.nombre());
            sentencia.setString(2, empresa.nif());
            sentencia.setString(3, empresa.direccion());
            sentencia.setString(4, empresa.codigoPostal());
            sentencia.setString(5, empresa.localidad());
            sentencia.setString(6, empresa.telefono());
            sentencia.setString(7, empresa.email());
            sentencia.setString(8, empresa.logo().isEmpty() ? null : empresa.logo());
            if (!nueva) {
                sentencia.setInt(9, id);
            }
            sentencia.executeUpdate();
            if (nueva) {
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    claves.next();
                    id = claves.getInt(1);
                }
            }
            return empresa.conId(id);
        }
    }

    /** Cambia solo la ruta del logo (al restaurar una copia, el logo vuelve a otra ruta). */
    public void cambiarLogo(String ruta) throws SQLException {
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement("UPDATE empresa SET logo_path = ?")) {
            sentencia.setString(1, ruta == null || ruta.isBlank() ? null : ruta);
            sentencia.executeUpdate();
        }
    }
}
