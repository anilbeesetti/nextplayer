package dev.anilbeesetti.nextplayer.core.data.repository

/**
 * Manages the vault PIN and biometric unlock preference.
 */
interface VaultPinRepository {

    /**
     * Returns `true` if a vault PIN has been set up.
     */
    suspend fun hasPinSet(): Boolean

    /**
     * Hashes and stores [pin] as the vault PIN, replacing any existing one.
     * [keepBiometricUnlock] retains the existing opt-in during an authenticated PIN change.
     */
    suspend fun setPin(pin: String, keepBiometricUnlock: Boolean = false)

    /**
     * Returns `true` if [pin] matches the currently stored vault PIN.
     */
    suspend fun verifyPin(pin: String): Boolean

    /** Whether the user has enabled biometric unlock after confirming with a biometric scan. */
    suspend fun isBiometricEnabled(): Boolean

    suspend fun setBiometricEnabled(enabled: Boolean)
}
