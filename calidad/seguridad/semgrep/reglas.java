// Ejemplos para probar las reglas. No forman parte de la aplicación.
class Consultas {
    static final String CAMPOS = "id, nombre";

    void consultas(JdbcClient db, String socio) {
        // ruleid: sql-armado-con-texto
        db.sql("SELECT * FROM socio WHERE codigo = " + socio).query();
        // ruleid: sql-armado-con-texto
        db.sql("SELECT * FROM socio WHERE codigo = '" + socio + "' OR nombre = '" + socio + "'").query();
        // ruleid: sql-armado-con-texto
        db.sql("SELECT * FROM socio WHERE codigo = %s".formatted(socio)).query();
        // ok: sql-armado-con-texto
        db.sql("SELECT " + CAMPOS + " FROM socio WHERE codigo = :socio").param("socio", socio).query();
    }
}

// ruleid: demo-sin-perfil
@RestController
@RequestMapping("/demo")
class SinPerfil {}

// ok: demo-sin-perfil
@RestController
@RequestMapping("/demo")
@Profile("demo")
class ConPerfil {}
