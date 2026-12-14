CREATE TABLE IF NOT EXISTS actividades (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre TEXT NOT NULL,
    modulo TEXT NOT NULL,
    curso INTEGER NOT NULL,
    contenido TEXT NOT NULL,
    objetivo TEXT NOT NULL,
    dificultad INTEGER NOT NULL,
    instrucciones TEXT NOT NULL,
    intentosPermitidos INTEGER NOT NULL,
    estado TEXT NOT NULL DEFAULT 'BORRADOR',
    textoTitulo TEXT,
    textoCuerpo TEXT,
    imagenRuta TEXT
);

CREATE TABLE IF NOT EXISTS asignaciones (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    estudianteId INTEGER NOT NULL,
    actividadId INTEGER NOT NULL,
    asistenteId INTEGER NOT NULL,
    codigo TEXT NOT NULL,
    creadaEn INTEGER NOT NULL,
    venceEn INTEGER NOT NULL,
    estado TEXT NOT NULL DEFAULT 'PENDIENTE'
);

CREATE TABLE IF NOT EXISTS usuarios (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    alias TEXT NOT NULL COLLATE NOCASE UNIQUE,
    rol TEXT NOT NULL CHECK (
        rol IN ('ADMIN', 'DOCENTE', 'ASISTENTE', 'ESTUDIANTE')
    ),
    hashClave TEXT NOT NULL,
    sal TEXT NOT NULL,
    activo INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    ultimoAcceso INTEGER
);

CREATE TABLE IF NOT EXISTS sesiones (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuarioId INTEGER NOT NULL,
    tokenHash TEXT NOT NULL UNIQUE,
    creadaEn INTEGER NOT NULL,
    venceEn INTEGER NOT NULL,
    FOREIGN KEY (usuarioId) REFERENCES usuarios(id)
);

CREATE INDEX IF NOT EXISTS idx_sesiones_usuario
ON sesiones(usuarioId);

CREATE INDEX IF NOT EXISTS idx_sesiones_vencimiento
ON sesiones(venceEn);

