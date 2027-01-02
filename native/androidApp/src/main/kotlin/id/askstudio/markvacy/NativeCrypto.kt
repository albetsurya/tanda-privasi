package id.askstudio.markvacy

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-based authenticated envelope. Compatible with WebCrypto PBKDF2 UTF-8 on API 26+. */
internal object NativeCrypto {
    val magic="MKVNAT01".toByteArray(Charsets.US_ASCII)
    val legacyMagic="MKVBAK01".toByteArray(Charsets.US_ASCII)
    private const val rounds=600_000
    private fun derive(password:String,salt:ByteArray):ByteArray{
        val chars=password.toCharArray()
        try{
            val spec=PBEKeySpec(chars,salt,rounds,256)
            try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            catch(_:java.security.NoSuchAlgorithmException){
                // API 24/25 fallback matching RFC 8018, one SHA-256 output block.
                val bytes=password.toByteArray(Charsets.UTF_8)
                try{val mac=Mac.getInstance("HmacSHA256");mac.init(SecretKeySpec(bytes,"HmacSHA256"));var u=mac.doFinal(salt+byteArrayOf(0,0,0,1));val out=u.clone()
                    repeat(rounds-1){val next=mac.doFinal(u);u.fill(0);u=next;for(i in out.indices)out[i]=(out[i].toInt() xor u[i].toInt()).toByte()};u.fill(0);return out
                }finally{bytes.fill(0)}
            }finally{spec.clearPassword()}
        }finally{chars.fill('\u0000')}
    }
    fun seal(plain:ByteArray,password:String,header:ByteArray=magic,minimumPasswordLength:Int=12):ByteArray{
        require(password.length>=minimumPasswordLength){"Gunakan minimal $minimumPasswordLength karakter."}
        val rng=SecureRandom();val salt=ByteArray(16).also{rng.nextBytes(it)};val iv=ByteArray(12).also{rng.nextBytes(it)}
        val key=derive(password,salt)
        try{val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv));cipher.updateAAD(header);return header+salt+iv+cipher.doFinal(plain)}
        finally{key.fill(0)}
    }
    fun open(bytes:ByteArray,password:String):Pair<Boolean,ByteArray>{
        require(bytes.size in 52..(52*1024*1024)){"Ukuran cadangan tidak didukung."}
        val header=bytes.copyOfRange(0,8)
        val legacy=header.contentEquals(legacyMagic)
        require(legacy||header.contentEquals(magic)){"Bukan cadangan Markvacy."}
        val key=derive(password,bytes.copyOfRange(8,24))
        try{val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,bytes.copyOfRange(24,36)));cipher.updateAAD(header)
            return legacy to try{cipher.doFinal(bytes,36,bytes.size-36)}catch(_:javax.crypto.AEADBadTagException){error("Kata sandi salah atau cadangan rusak.")}
        }finally{key.fill(0)}
    }
}
