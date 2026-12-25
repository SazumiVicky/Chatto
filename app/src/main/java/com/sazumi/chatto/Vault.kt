package com.sazumi.chatto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object Vault {
    private const val sazumi_alias = "chatto"
    private const val sazumi_database = "chatto.db"

    fun open(sazumi_context: Context): ChattoDb {
        System.loadLibrary("sqlcipher")
        val sazumi_secret = databaseKey(sazumi_context)
        val sazumi_password = "x'" + sazumi_secret.joinToString("") { "%02x".format(it) } + "'"
        return Room.databaseBuilder(sazumi_context, ChattoDb::class.java, sazumi_database)
            .openHelperFactory(SupportOpenHelperFactory(sazumi_password.toByteArray()))
            .addMigrations(sazumi_emoji, sazumi_pin, sazumi_badge, sazumi_preview)
            .build()
    }

    private val sazumi_emoji = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Love ADD COLUMN sazumi_emoji TEXT NOT NULL DEFAULT ''")
    }

    private val sazumi_pin = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Chat ADD COLUMN sazumi_pinned INTEGER NOT NULL DEFAULT 0")
    }

    private val sazumi_badge = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Person ADD COLUMN sazumi_official INTEGER NOT NULL DEFAULT 0")
    }

    private val sazumi_preview = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Message ADD COLUMN sazumi_link TEXT NOT NULL DEFAULT ''")
    }

    private fun databaseKey(sazumi_context: Context): ByteArray {
        val sazumi_file = File(sazumi_context.noBackupFilesDir, "database.key")
        if (sazumi_file.exists()) {
            val sazumi_bytes = sazumi_file.readBytes()
            val sazumi_wrapper = keystore().getKey(sazumi_alias, null) as SecretKey?
            if (sazumi_wrapper != null && sazumi_bytes.size > 12) {
                val sazumi_cipher = Cipher.getInstance("AES/GCM/NoPadding")
                sazumi_cipher.init(Cipher.DECRYPT_MODE, sazumi_wrapper, GCMParameterSpec(128, sazumi_bytes, 0, 12))
                return sazumi_cipher.doFinal(sazumi_bytes, 12, sazumi_bytes.size - 12)
            }
        }
        sazumi_context.deleteDatabase(sazumi_database)
        val sazumi_secret = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val sazumi_cipher = Cipher.getInstance("AES/GCM/NoPadding")
        sazumi_cipher.init(Cipher.ENCRYPT_MODE, newWrapper())
        val sazumi_draft = File(sazumi_context.noBackupFilesDir, "database.key.new")
        sazumi_draft.writeBytes(sazumi_cipher.iv + sazumi_cipher.doFinal(sazumi_secret))
        check(sazumi_draft.renameTo(sazumi_file))
        return sazumi_secret
    }

    private fun keystore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun newWrapper(): SecretKey {
        val sazumi_generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        sazumi_generator.init(
            KeyGenParameterSpec.Builder(sazumi_alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return sazumi_generator.generateKey()
    }
}
