import com.android.apksig.ApkVerifier;
import java.io.File;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Read the verified certificate directly, independent of apksigner's CLI output. */
class VerifyUpdateSigner {
    public static void main(String[] args) throws Exception {
        var result = new ApkVerifier.Builder(new File(args[0])).build().verify();
        if (!result.isVerified() || result.getSignerCertificates().size() != 1) {
            throw new IllegalArgumentException("Expected one verified APK signer. " + result.getErrors());
        }
        var certificate = result.getSignerCertificates().get(0);
        var digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
        System.out.println(HexFormat.of().formatHex(digest));
    }
}
