# Preserve line number information for stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room Database entities & DAOs
-keep class fr.jnda.android.flashalert.poko.** { *; }
-keep class fr.jnda.android.flashalert.db.** { *; }

# Keep Haoke signed update verifier & BouncyCastle Ed25519 primitives
-keep class fr.jnda.android.flashalert.updates.** { *; }
-keep class org.bouncycastle.crypto.params.Ed25519PublicKeyParameters { *; }
-keep class org.bouncycastle.crypto.signers.Ed25519Signer { *; }
-keep class org.bouncycastle.util.encoders.Base64 { *; }
-dontwarn org.bouncycastle.**
