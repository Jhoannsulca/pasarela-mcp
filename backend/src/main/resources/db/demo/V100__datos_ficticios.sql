-- DATOS FICTICIOS para el perfil `demo`. Ningún registro corresponde a una persona o sistema real.
-- Generado con semilla fija. Los socios S-0001 a S-0007 son casos preparados a mano.
CREATE SCHEMA mock_core;
CREATE TABLE mock_core.member (
  code text PRIMARY KEY, dni text NOT NULL UNIQUE, full_name text NOT NULL, phone text NOT NULL, agency text NOT NULL,
  credit_type text NOT NULL, income numeric(12,2) NOT NULL, spouse_income numeric(12,2) NOT NULL,
  legal_deductions numeric(12,2) NOT NULL, family_expenses numeric(12,2) NOT NULL, business_costs numeric(12,2) NOT NULL);
CREATE TABLE mock_core.loan (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, member_code text NOT NULL REFERENCES mock_core.member(code),
  holder text NOT NULL, kind text NOT NULL, credit_type text NOT NULL, balance numeric(12,2) NOT NULL,
  installment numeric(12,2), account text NOT NULL);
-- Las vistas exponen solo lo necesario: el teléfono, por ejemplo, no sale del core.
CREATE VIEW mock_core.v_member AS SELECT code, dni, full_name, agency, credit_type, income, spouse_income,
  legal_deductions, family_expenses, business_costs FROM mock_core.member;
CREATE VIEW mock_core.v_loan AS SELECT * FROM mock_core.loan;

CREATE SCHEMA mock_bureau;
CREATE TABLE mock_bureau.debt (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, dni text NOT NULL, entity text NOT NULL, holder text NOT NULL,
  kind text NOT NULL, credit_type text NOT NULL, balance numeric(12,2) NOT NULL, installment numeric(12,2));
CREATE INDEX ON mock_bureau.debt (dni);
CREATE VIEW mock_bureau.v_debt AS SELECT * FROM mock_bureau.debt;

CREATE SCHEMA mock_kb;
CREATE TABLE mock_kb.article (
  code text PRIMARY KEY, title text NOT NULL, category text NOT NULL, content text NOT NULL, updated_on date NOT NULL,
  search tsvector GENERATED ALWAYS AS (
    setweight(to_tsvector('spanish', title), 'A') || setweight(to_tsvector('spanish', content), 'C')) STORED);
CREATE INDEX ON mock_kb.article USING gin (search);

INSERT INTO mock_core.member (code, dni, full_name, phone, agency, credit_type, income, spouse_income, legal_deductions, family_expenses, business_costs) VALUES
  ('S-0001', '99000001', 'Alba Prueba Demo', '900000001', 'Centro', 'CONSUMO', 4000, 0, 500, 1000, 0),
  ('S-0002', '99000002', 'Bruno Ejemplo Muestra', '900000002', 'Centro', 'CONSUMO', 3200, 0, 416, 784, 0),
  ('S-0003', '99000003', 'Celia Ficticio Ensayo', '900000003', 'Centro', 'CONSUMO', 3000, 1500, 390, 1110, 0),
  ('S-0004', '99000004', 'Darío Modelo Prueba', '900000004', 'Norte', 'MICROEMPRESA', 6000, 0, 0, 1500, 1500),
  ('S-0005', '99000005', 'Elsa Simulado Demo', '900000005', 'Norte', 'CONSUMO', 4000, 0, 500, 1000, 0),
  ('S-0006', '99000006', 'Fabio Muestra Ejemplo', '900000006', 'Centro', 'CONSUMO', 1500, 0, 195, 1400, 0),
  ('S-0007', '99000007', 'Gina Ensayo Ficticio', '900000007', 'Centro', 'CONSUMO', 4000, 0, 500, 1000, 0),
  ('S-0008', '99000008', 'Gina Ejemplo Demo', '900000008', 'Sur', 'CONSUMO', 4521.05, 0, 587.74, 1124.33, 0),
  ('S-0009', '99000009', 'Darío Ejemplo Muestra', '900000009', 'Centro', 'HIPOTECARIO', 8390.91, 4275.63, 1090.82, 3505.89, 0),
  ('S-0010', '99000010', 'Alba Prueba Ensayo', '900000010', 'Sur', 'PEQUENA_EMPRESA', 15228.8, 9739.14, 0, 5653.3, 3553.1),
  ('S-0011', '99000011', 'Tania Ficticio Muestra', '900000011', 'Sur', 'MICROEMPRESA', 7200.27, 0, 0, 2080.12, 2164.5),
  ('S-0012', '99000012', 'Alba Simulado Prueba', '900000012', 'Centro', 'MICROEMPRESA', 3374.34, 0, 0, 977.61, 727.2),
  ('S-0013', '99000013', 'Paco Demo Modelo', '900000013', 'Centro', 'CONSUMO', 2316.08, 0, 301.09, 613.23, 0),
  ('S-0014', '99000014', 'Fabio Ejemplo Ficticio', '900000014', 'Norte', 'CONSUMO', 3768.13, 0, 489.86, 947.45, 0),
  ('S-0015', '99000015', 'Fabio Modelo Demo', '900000015', 'Centro', 'MICROEMPRESA', 6869.78, 0, 0, 1953.19, 1870.75),
  ('S-0016', '99000016', 'Gina Simulado Ficticio', '900000016', 'Centro', 'MICROEMPRESA', 3021.23, 1323.38, 0, 997.55, 688.25),
  ('S-0017', '99000017', 'Olga Prueba Demo', '900000017', 'Norte', 'MICROEMPRESA', 6505.03, 0, 0, 1728.87, 2072.81),
  ('S-0018', '99000018', 'Saúl Prueba Modelo', '900000018', 'Centro', 'CONSUMO', 4637.97, 0, 602.94, 991.45, 0),
  ('S-0019', '99000019', 'Karen Ficticio Ejemplo', '900000019', 'Norte', 'CONSUMO', 2765.36, 0, 359.5, 781.24, 0),
  ('S-0020', '99000020', 'Karen Muestra Ficticio', '900000020', 'Sur', 'CONSUMO', 2403.08, 0, 312.4, 723.57, 0),
  ('S-0021', '99000021', 'Karen Demo Modelo', '900000021', 'Centro', 'CONSUMO', 2077.36, 0, 270.06, 577.15, 0),
  ('S-0022', '99000022', 'Mara Simulado Ensayo', '900000022', 'Sur', 'HIPOTECARIO', 5802.83, 0, 754.37, 1343.02, 0),
  ('S-0023', '99000023', 'Darío Muestra Ensayo', '900000023', 'Sur', 'HIPOTECARIO', 3819.48, 0, 496.53, 1118.58, 0),
  ('S-0024', '99000024', 'Fabio Ficticio Modelo', '900000024', 'Norte', 'CONSUMO', 4566.44, 0, 593.64, 1252.83, 0),
  ('S-0025', '99000025', 'Víctor Prueba Ensayo', '900000025', 'Sur', 'CONSUMO', 4214.52, 0, 547.89, 1175.94, 0),
  ('S-0026', '99000026', 'Olga Ejemplo Ficticio', '900000026', 'Centro', 'MICROEMPRESA', 3212.85, 0, 0, 674.05, 1064.26),
  ('S-0027', '99000027', 'Darío Modelo Ficticio', '900000027', 'Sur', 'MICROEMPRESA', 5916.6, 0, 0, 1734.8, 1521.57),
  ('S-0028', '99000028', 'Joel Prueba Ejemplo', '900000028', 'Centro', 'PEQUENA_EMPRESA', 10682.9, 7479.4, 0, 4540.33, 2902.12),
  ('S-0029', '99000029', 'Alba Ejemplo Prueba', '900000029', 'Sur', 'CONSUMO', 4327.88, 1316.26, 562.62, 1212.89, 0),
  ('S-0030', '99000030', 'Olga Demo Prueba', '900000030', 'Sur', 'CONSUMO', 4790.52, 0, 622.77, 1042.44, 0),
  ('S-0031', '99000031', 'Darío Prueba Muestra', '900000031', 'Centro', 'CONSUMO', 2953.81, 0, 384.0, 612.77, 0),
  ('S-0032', '99000032', 'Mara Modelo Ensayo', '900000032', 'Norte', 'CONSUMO', 2668.65, 0, 346.92, 818.58, 0),
  ('S-0033', '99000033', 'Gina Ensayo Prueba', '900000033', 'Norte', 'CONSUMO', 4169.67, 2251.28, 542.06, 2042.09, 0),
  ('S-0034', '99000034', 'Tania Modelo Muestra', '900000034', 'Sur', 'MICROEMPRESA', 5011.06, 0, 0, 1567.58, 1021.29),
  ('S-0035', '99000035', 'Alba Simulado Demo', '900000035', 'Sur', 'CONSUMO', 2650.16, 0, 344.52, 679.54, 0),
  ('S-0036', '99000036', 'Leo Demo Simulado', '900000036', 'Norte', 'CONSUMO', 5182.56, 0, 673.73, 1083.6, 0),
  ('S-0037', '99000037', 'Tania Modelo Ejemplo', '900000037', 'Sur', 'HIPOTECARIO', 7190.05, 0, 934.71, 1739.8, 0),
  ('S-0038', '99000038', 'Inés Demo Muestra', '900000038', 'Norte', 'CONSUMO', 3135.75, 0, 407.65, 958.77, 0),
  ('S-0039', '99000039', 'Víctor Prueba Ensayo', '900000039', 'Sur', 'CONSUMO', 3881.09, 0, 504.54, 920.35, 0),
  ('S-0040', '99000040', 'Joel Prueba Simulado', '900000040', 'Centro', 'CONSUMO', 4125.53, 3064.51, 536.32, 1579.34, 0);

INSERT INTO mock_core.loan (member_code, holder, kind, credit_type, balance, installment, account) VALUES
  ('S-0001', 'SOCIO', 'DIRECTA', 'CONSUMO', 6000, 500, '0011000001167850'),
  ('S-0002', 'SOCIO', 'DIRECTA', 'CONSUMO', 5200, 430, '0011000002682169'),
  ('S-0003', 'SOCIO', 'DIRECTA', 'CONSUMO', 7000, 600, '0011000003739718'),
  ('S-0004', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 12000, 900, '0011000004892491'),
  ('S-0005', 'SOCIO', 'DIRECTA', 'CONSUMO', 9000, 1000, '0011000005815745'),
  ('S-0006', 'SOCIO', 'DIRECTA', 'CONSUMO', 1200, 120, '0011000006845104'),
  ('S-0007', 'SOCIO', 'DIRECTA', 'CONSUMO', 900, 80, '0011000007115115'),
  ('S-0008', 'SOCIO', 'DIRECTA', 'CONSUMO', 16569.83, 993.73, '0011000008430128'),
  ('S-0009', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 291013.25, 2891.16, '0011000009553154'),
  ('S-0010', 'SOCIO', 'DIRECTA', 'PEQUENA_EMPRESA', 156264.91, 8147.16, '0011000010749094'),
  ('S-0011', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1810.99, 129.94, '0011000011131122'),
  ('S-0012', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 8419.14, 604.08, '0011000012903691'),
  ('S-0013', 'SOCIO', 'DIRECTA', 'CONSUMO', 9766.69, 585.73, '0011000013197310'),
  ('S-0014', 'SOCIO', 'DIRECTA', 'CONSUMO', 2577.03, 154.55, '0011000014240999'),
  ('S-0015', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 2946.45, 211.41, '0011000015921987'),
  ('S-0016', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 4485.39, 321.83, '0011000016769842'),
  ('S-0017', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1246.95, 89.47, '0011000017049944'),
  ('S-0018', 'SOCIO', 'DIRECTA', 'CONSUMO', 31754.86, 1904.41, '0011000018159706'),
  ('S-0019', 'SOCIO', 'DIRECTA', 'CONSUMO', 3767.08, 225.92, '0011000019103144'),
  ('S-0020', 'SOCIO', 'DIRECTA', 'CONSUMO', 1447.34, 86.8, '0011000020576384'),
  ('S-0021', 'SOCIO', 'DIRECTA', 'CONSUMO', 3415.25, 204.82, '0011000021210076'),
  ('S-0022', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 36237.25, 360.01, '0011000022443988'),
  ('S-0023', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 8133.02, 80.8, '0011000023224348'),
  ('S-0024', 'SOCIO', 'DIRECTA', 'CONSUMO', 23980.26, 1438.15, '0011000024742491'),
  ('S-0025', 'SOCIO', 'DIRECTA', 'CONSUMO', 17754.21, 1064.76, '0011000025911269'),
  ('S-0026', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 2431.75, 174.48, '0011000026247345'),
  ('S-0027', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1783.67, 127.98, '0011000027259867'),
  ('S-0028', 'SOCIO', 'DIRECTA', 'PEQUENA_EMPRESA', 40106.38, 2091.02, '0011000028068670'),
  ('S-0029', 'SOCIO', 'DIRECTA', 'CONSUMO', 2513.0, 150.71, '0011000029318654'),
  ('S-0030', 'SOCIO', 'DIRECTA', 'CONSUMO', 2817.3, 168.96, '0011000030543008'),
  ('S-0031', 'SOCIO', 'DIRECTA', 'CONSUMO', 15816.32, 948.54, '0011000031823112'),
  ('S-0032', 'SOCIO', 'DIRECTA', 'CONSUMO', 6549.53, 392.79, '0011000032710825'),
  ('S-0033', 'SOCIO', 'DIRECTA', 'CONSUMO', 9186.42, 550.93, '0011000033423384'),
  ('S-0034', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 2425.76, 174.05, '0011000034119506'),
  ('S-0035', 'SOCIO', 'DIRECTA', 'CONSUMO', 6880.18, 412.62, '0011000035496005'),
  ('S-0036', 'SOCIO', 'DIRECTA', 'CONSUMO', 3935.15, 236.0, '0011000036431859'),
  ('S-0037', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 138906.6, 1380.01, '0011000037244085'),
  ('S-0038', 'SOCIO', 'DIRECTA', 'CONSUMO', 12053.24, 722.86, '0011000038539946'),
  ('S-0039', 'SOCIO', 'DIRECTA', 'CONSUMO', 4245.3, 254.6, '0011000039705790'),
  ('S-0040', 'SOCIO', 'DIRECTA', 'CONSUMO', 35686.18, 2140.18, '0011000040292970');

INSERT INTO mock_bureau.debt (dni, entity, holder, kind, credit_type, balance, installment) VALUES
  ('99000002', 'Banco A', 'SOCIO', 'DIRECTA', 'CONSUMO', 4100, 350),
  ('99000002', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 3000, NULL),
  ('99000003', 'Banco B', 'CONYUGE', 'DIRECTA', 'CONSUMO', 3500, 300),
  ('99000004', 'Banco A', 'SOCIO', 'POTENCIAL', 'MICROEMPRESA', 10000, NULL),
  ('99000007', 'Banco A', 'SOCIO', 'DIRECTA', 'CONSUMO', 400, 40),
  ('99000007', 'Banco B', 'SOCIO', 'DIRECTA', 'CONSUMO', 400, 40),
  ('99000007', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 400, 40),
  ('99000007', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 400, 40),
  ('99000007', 'Banco B', 'CONYUGE', 'DIRECTA', 'CONSUMO', 5000, 450),
  ('99000009', 'COOPAC E', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 290561.31, NULL),
  ('99000011', 'Financiera D', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1882.91, 135.1),
  ('99000011', 'Caja C', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 3292.93, NULL),
  ('99000014', 'COOPAC E', 'SOCIO', 'DIRECTA', 'CONSUMO', 1648.6, 98.87),
  ('99000014', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 2326.24, 139.51),
  ('99000014', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 3578.99, NULL),
  ('99000015', 'Caja C', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 2816.42, NULL),
  ('99000017', 'COOPAC E', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1564.86, 112.28),
  ('99000017', 'Financiera D', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1822.84, 130.79),
  ('99000017', 'Banco B', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 2469.8, NULL),
  ('99000019', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 2233.03, 133.92),
  ('99000019', 'COOPAC E', 'SOCIO', 'DIRECTA', 'CONSUMO', 4418.88, NULL),
  ('99000020', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 1144.36, 68.63),
  ('99000020', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 570.26, 34.2),
  ('99000020', 'Banco B', 'SOCIO', 'DIRECTA', 'CONSUMO', 703.33, 42.18),
  ('99000021', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 4015.52, 240.82),
  ('99000021', 'Banco B', 'SOCIO', 'DIRECTA', 'CONSUMO', 2936.86, 176.13),
  ('99000022', 'Caja C', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 44854.43, 445.62),
  ('99000022', 'Banco A', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 45625.45, 453.28),
  ('99000022', 'Financiera D', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 36156.72, 359.21),
  ('99000023', 'Financiera D', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 8090.75, 80.38),
  ('99000023', 'Caja C', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 4997.58, NULL),
  ('99000023', 'Banco A', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 8798.36, NULL),
  ('99000026', 'Caja C', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1742.42, 125.02),
  ('99000027', 'Financiera D', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1527.37, 109.59),
  ('99000027', 'Banco B', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 1645.56, NULL),
  ('99000028', 'COOPAC E', 'SOCIO', 'DIRECTA', 'PEQUENA_EMPRESA', 44930.22, NULL),
  ('99000029', 'COOPAC E', 'SOCIO', 'DIRECTA', 'CONSUMO', 2846.15, 170.69),
  ('99000029', 'Banco A', 'SOCIO', 'DIRECTA', 'CONSUMO', 2000.26, NULL),
  ('99000029', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 2471.81, 148.24),
  ('99000030', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 1910.38, 114.57),
  ('99000033', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 11057.95, 663.17),
  ('99000034', 'COOPAC E', 'SOCIO', 'DIRECTA', 'MICROEMPRESA', 3364.56, NULL),
  ('99000035', 'COOPAC E', 'SOCIO', 'DIRECTA', 'CONSUMO', 4413.71, NULL),
  ('99000036', 'Caja C', 'SOCIO', 'DIRECTA', 'CONSUMO', 4162.09, 249.61),
  ('99000036', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 1982.25, 118.88),
  ('99000037', 'COOPAC E', 'SOCIO', 'DIRECTA', 'HIPOTECARIO', 162823.52, NULL),
  ('99000039', 'Financiera D', 'SOCIO', 'DIRECTA', 'CONSUMO', 6938.71, NULL),
  ('99000039', 'Banco B', 'SOCIO', 'DIRECTA', 'CONSUMO', 9851.39, NULL);

INSERT INTO mock_kb.article (code, title, category, content, updated_on) VALUES
  ('KB-001', 'Usuario bloqueado por intentos fallidos', 'ACCESO', '1. Confirma la identidad de la persona llamando a su anexo registrado.
2. Comprueba que el bloqueo sea por contraseña errada y no por una alerta de seguridad.
3. Desbloquea la cuenta y pide que cambie la contraseña.
4. Si se vuelve a bloquear el mismo día, busca equipos con una clave antigua guardada.', '2026-12-01'),
  ('KB-002', 'Migración del core a SQL Server: preparación', 'BASE_DE_DATOS', 'EJEMPLO GENÉRICO. Reemplázalo por el procedimiento aprobado.
1. Inventaría versión, intercalación, tamaño, trabajos del Agente, servidores vinculados e inicios de sesión.
2. Confirma con el proveedor qué versión y nivel de compatibilidad admite el sistema.
3. Ejecuta DBCC CHECKDB en el origen y resuelve los errores antes de seguir.
4. Haz una copia completa con CHECKSUM y pruébala: restáurala en un ambiente de ensayo.
5. Mide la duración en el ensayo y acuerda la ventana de corte y el responsable de la decisión final.', '2026-12-01'),
  ('KB-003', 'Migración del core a SQL Server: ejecución y validación', 'BASE_DE_DATOS', 'EJEMPLO GENÉRICO. Reemplázalo por el procedimiento aprobado.
1. Detén la aplicación y confirma que no queden sesiones con escritura.
2. Haz la copia final con CHECKSUM y restáurala en el servidor nuevo.
3. Vincula los usuarios huérfanos con ALTER USER ... WITH LOGIN.
4. Recrea trabajos, servidores vinculados y permisos. Usa cuentas con privilegio mínimo.
5. Ejecuta DBCC CHECKDB y actualiza estadísticas.
6. Compara conteos y saldos de control con el origen. Operaciones firma la conformidad.
7. Cambia la conexión de la aplicación y prueba los procesos críticos.', '2026-12-01'),
  ('KB-004', 'Migración del core a SQL Server: reversa', 'BASE_DE_DATOS', 'EJEMPLO GENÉRICO. Reemplázalo por el procedimiento aprobado.
1. Mantén el servidor de origen intacto y en solo lectura hasta cerrar la migración.
2. Si falla una validación crítica antes de abrir a usuarios, devuelve la conexión al origen.
3. Una copia hecha en una versión más nueva de SQL Server no se restaura en una anterior. Después de abrir a usuarios, volver atrás exige traspasar los datos nuevos.
4. Registra la causa y programa otra ventana.', '2026-12-01'),
  ('KB-005', 'La VPN se desconecta', 'RED', '1. Prueba con otra red.
2. Actualiza el cliente VPN.
3. Confirma que el segundo factor esté vigente.
4. Si se corta cada pocos minutos, adjunta el registro del cliente al ticket.', '2026-12-01'),
  ('KB-006', 'Correo sospechoso o phishing', 'SEGURIDAD', '1. No abras enlaces ni adjuntos.
2. Reenvía el correo como adjunto a seguridad.
3. Si la persona escribió su clave, cámbiala de inmediato y cierra sus sesiones.
4. Busca si otras personas recibieron el mismo correo.', '2026-12-01'),
  ('KB-007', 'El cierre de caja no cuadra', 'CORE', '1. Compara el arqueo con el reporte de operaciones.
2. Busca extornos del día.
3. No corrijas asientos desde la base de datos. La corrección la registra Operaciones.', '2026-12-01'),
  ('KB-008', 'La impresora o ticketera no imprime', 'EQUIPOS', '1. Revisa papel, tapa y cable.
2. Reinicia la cola de impresión.
3. Si la luz roja continúa, instala el equipo de respaldo.', '2026-12-01'),
  ('KB-009', 'Restaurar una copia de seguridad de SQL Server', 'BASE_DE_DATOS', '1. Comprueba el archivo con RESTORE VERIFYONLY ... WITH CHECKSUM.
2. Restaura con otro nombre para no sobrescribir la base actual.
3. Aplica la copia diferencial y las de registro, en orden.
4. Ejecuta DBCC CHECKDB antes de entregarla.', '2026-12-01');

GRANT USAGE ON SCHEMA mock_core, mock_bureau TO core_reader;
GRANT SELECT ON mock_core.v_member, mock_core.v_loan, mock_bureau.v_debt TO core_reader;
GRANT USAGE ON SCHEMA mock_kb TO gateway_app;
GRANT SELECT ON mock_kb.article TO gateway_app;

-- La demostración debe funcionar a cualquier hora. Fuera de ella rige el horario de V3.
UPDATE gw.tool_grant SET allowed_from = '00:00', allowed_to = '24:00', updated_by = 'demo';
