package pe.uni.fiee.urna.model;

/** Fila de padron.cuenta (con datos básicos de la persona). */
public record Cuenta(int id, Persona persona, byte[] passwordHash, byte[] passwordSal,
                     int passwordIteraciones, byte[] totpSecretoCifrado, boolean totpActivo,
                     boolean bloqueada, boolean activa) {
}
