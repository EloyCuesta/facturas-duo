package com.facturas.datos;

import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** El historial de facturas generadas. */
public final class FacturaRepositorio {
    private static final String COLUMNAS = "id, numero, fecha, cliente_id, cliente_nombre, concepto,"
            + " base_imponible, iva, total, pdf_path, forma_pago, created_at";
    /** {@link #patron(String)} escapa % y _ con la barra invertida. */
    private static final String ESCAPE = " ESCAPE '\\'";

    private final BaseDatos db;

    public FacturaRepositorio(BaseDatos db) {
        this.db = db;
    }

    /**
     * Busca por trozos de texto; los filtros vacíos no cuentan. La fecha vale
     * como «25/01/2024», «2024-01-25» o un trozo («/01/2024»).
     */
    public List<FacturaGuardada> buscar(String cliente, String numero, String fecha) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNAS + " FROM facturas WHERE 1 = 1");
        List<String> parametros = new ArrayList<>();
        if (cliente != null && !cliente.isBlank()) {
            sql.append(" AND LOWER(cliente_nombre) LIKE ?" + ESCAPE);
            parametros.add(patron(cliente));
        }
        if (numero != null && !numero.isBlank()) {
            sql.append(" AND LOWER(numero) LIKE ?" + ESCAPE);
            parametros.add(patron(numero));
        }
        if (fecha != null && !fecha.isBlank()) {
            sql.append(" AND (FORMATDATETIME(fecha, 'dd/MM/yyyy') LIKE ?" + ESCAPE
                    + " OR CAST(fecha AS VARCHAR) LIKE ?" + ESCAPE + ")");
            parametros.add(patron(fecha));
            parametros.add(patron(fecha));
        }
        sql.append(" ORDER BY created_at DESC, id DESC");

        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement(sql.toString())) {
            for (int i = 0; i < parametros.size(); i++) {
                sentencia.setString(i + 1, parametros.get(i));
            }
            try (ResultSet filas = sentencia.executeQuery()) {
                List<FacturaGuardada> facturas = new ArrayList<>();
                while (filas.next()) {
                    facturas.add(leer(filas));
                }
                return facturas;
            }
        }
    }

    public Set<String> numeros() throws SQLException {
        try (Connection conexion = db.conexion();
             Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery("SELECT DISTINCT numero FROM facturas")) {
            Set<String> numeros = new HashSet<>();
            while (filas.next()) {
                numeros.add(filas.getString(1).trim());
            }
            return numeros;
        }
    }

    /** El número más alto del historial (de los que son solo cifras), para saber por dónde seguir. */
    public Optional<Long> ultimoNumero() throws SQLException {
        Optional<Long> mayor = Optional.empty();
        for (String numero : numeros()) {
            if (!numero.matches("[0-9]{1,18}")) {
                continue;
            }
            long valor = Long.parseLong(numero);
            if (mayor.isEmpty() || valor > mayor.get()) {
                mayor = Optional.of(valor);
            }
        }
        return mayor;
    }

    /** El PDF que el historial guarda para ese número, si lo tiene. */
    public Optional<Path> pdfDe(String numero) throws SQLException {
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "SELECT pdf_path FROM facturas WHERE numero = ? ORDER BY id DESC")) {
            sentencia.setString(1, numero);
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next() ? Optional.of(Path.of(fila.getString(1))) : Optional.empty();
            }
        }
    }

    public int contar() throws SQLException {
        try (Connection conexion = db.conexion();
             Statement sentencia = conexion.createStatement();
             ResultSet fila = sentencia.executeQuery("SELECT COUNT(*) FROM facturas")) {
            return fila.next() ? fila.getInt(1) : 0;
        }
    }

    /**
     * Guarda la factura en el lugar de las que ya tuvieran su número (las borra
     * y la inserta), en la transacción de la conexión que se pasa.
     */
    public FacturaGuardada sustituir(Connection conexion, FacturaGuardada factura) throws SQLException {
        try (PreparedStatement borrar = conexion.prepareStatement("DELETE FROM facturas WHERE numero = ?")) {
            borrar.setString(1, factura.numero());
            borrar.executeUpdate();
        }
        String sql = "INSERT INTO facturas (numero, fecha, cliente_id, cliente_nombre, concepto, base_imponible,"
                + " iva, total, pdf_path, forma_pago) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement sentencia = conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setString(1, factura.numero());
            sentencia.setObject(2, factura.fecha());
            if (factura.clienteId() == null) {
                sentencia.setNull(3, Types.INTEGER);
            } else {
                sentencia.setInt(3, factura.clienteId());
            }
            sentencia.setString(4, factura.clienteNombre());
            sentencia.setString(5, factura.concepto());
            sentencia.setBigDecimal(6, factura.base());
            sentencia.setBigDecimal(7, factura.iva());
            sentencia.setBigDecimal(8, factura.total());
            sentencia.setString(9, factura.pdf().toString());
            sentencia.setString(10, factura.formaPago() == null ? null : factura.formaPago().name());
            sentencia.executeUpdate();
            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                claves.next();
                return porId(conexion, claves.getInt(1)).orElseThrow();
            }
        }
    }

    /** Tras regenerar el PDF: el cliente, el concepto, la ruta y la forma de pago pueden cambiar. */
    public void actualizarTrasRegenerar(Connection conexion, FacturaGuardada factura) throws SQLException {
        String sql = "UPDATE facturas SET cliente_nombre = ?, concepto = ?, pdf_path = ?, forma_pago = ? WHERE id = ?";
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, factura.clienteNombre());
            sentencia.setString(2, factura.concepto());
            sentencia.setString(3, factura.pdf().toString());
            sentencia.setString(4, factura.formaPago() == null ? null : factura.formaPago().name());
            sentencia.setInt(5, factura.id());
            sentencia.executeUpdate();
        }
    }

    public Optional<FacturaGuardada> porId(int id) throws SQLException {
        try (Connection conexion = db.conexion()) {
            return porId(conexion, id);
        }
    }

    public void eliminar(int id) throws SQLException {
        try (Connection conexion = db.conexion();
             PreparedStatement sentencia = conexion.prepareStatement("DELETE FROM facturas WHERE id = ?")) {
            sentencia.setInt(1, id);
            sentencia.executeUpdate();
        }
    }

    private static Optional<FacturaGuardada> porId(Connection conexion, int id) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT " + COLUMNAS + " FROM facturas WHERE id = ?")) {
            sentencia.setInt(1, id);
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next() ? Optional.of(leer(fila)) : Optional.empty();
            }
        }
    }

    private static FacturaGuardada leer(ResultSet fila) throws SQLException {
        int clienteId = fila.getInt("cliente_id");
        Integer cliente = fila.wasNull() ? null : clienteId;
        Timestamp creada = fila.getTimestamp("created_at");
        return new FacturaGuardada(
                fila.getInt("id"),
                fila.getString("numero"),
                fila.getObject("fecha", LocalDate.class),
                cliente,
                fila.getString("cliente_nombre"),
                fila.getString("concepto"),
                fila.getBigDecimal("base_imponible"),
                fila.getBigDecimal("iva"),
                fila.getBigDecimal("total"),
                Path.of(fila.getString("pdf_path")),
                FormaPago.desde(fila.getString("forma_pago")),
                creada == null ? null : creada.toLocalDateTime());
    }

    private static String patron(String texto) {
        String escapado = texto.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
