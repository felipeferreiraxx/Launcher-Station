import com.android.apksig.ApkSigner;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAKey;
import java.util.*;

/**
 * An external JCA signer for apksig. The CI runner has a public certificate only.
 * It prepares the Android V2 signed data; the Windows operator signs it offline.
 * apksig builds and verifies the APK, including its signing block.
 */
public final class StationSigner {
    static final String FINGERPRINT="e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7";
    static X509Certificate cert;
    static Path request;
    static byte[] answer;
    static class Handle implements PrivateKey, RSAKey {
        public String getAlgorithm(){return "RSA";}
        public String getFormat(){return null;}
        public byte[] getEncoded(){return null;}
        public java.math.BigInteger getModulus(){return ((RSAKey)cert.getPublicKey()).getModulus();}
    }
    public static final class External extends SignatureSpi {
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private PublicKey verifying;
        protected void engineInitSign(PrivateKey key)throws InvalidKeyException{
            if(!(key instanceof Handle))throw new InvalidKeyException();
            bytes.reset();verifying=null;
        }
        protected void engineInitVerify(PublicKey key){verifying=key;bytes.reset();}
        protected void engineUpdate(byte b){bytes.write(b);}
        protected void engineUpdate(byte[] data,int at,int n){bytes.write(data,at,n);}
        protected byte[] engineSign()throws SignatureException{
            byte[] data=bytes.toByteArray();
            if(data.length<512||data.length>4096)throw new SignatureException("Unexpected signing data size");
            try{
                if(answer==null){
                    Files.write(request,data,StandardOpenOption.CREATE_NEW);
                    throw new SignatureException("Public signing request ready");
                }
                if(!Arrays.equals(data,Files.readAllBytes(request)))throw new SignatureException("Build changed");
                if(!valid(cert.getPublicKey(),data,answer))throw new SignatureException("Wrong response");
                return answer.clone();
            }catch(Exception e){throw new SignatureException(e);}
        }
        static boolean valid(PublicKey key,byte[] data,byte[] sig)throws GeneralSecurityException{
            Signature check=Signature.getInstance("SHA256withRSA","SunRsaSign");
            check.initVerify(key);check.update(data);return check.verify(sig);
        }
        protected boolean engineVerify(byte[] signature)throws SignatureException{
            try{return valid(verifying,bytes.toByteArray(),signature);}
            catch(GeneralSecurityException e){throw new SignatureException(e);}
        }
        @Deprecated protected void engineSetParameter(String k,Object v){throw new InvalidParameterException();}
        @Deprecated protected Object engineGetParameter(String k){throw new InvalidParameterException();}
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=3&&args.length!=4)throw new IllegalArgumentException("unsigned.apk signed.apk request [response]");
        try(InputStream input=Files.newInputStream(Path.of("checks/signing/station.pem"))){
            cert=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(input);
        }
        cert.checkValidity();cert.verify(cert.getPublicKey());
        String fp=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
        if(!fp.equals(FINGERPRINT))throw new SignatureException("Unrecognized signer");
        request=Path.of(args[2]);Path output=Path.of(args[1]);
        if(args.length==4)answer=Files.readAllBytes(Path.of(args[3]));
        if(answer==null&&Files.exists(request))throw new IllegalStateException("Stale request");
        Provider station=new Provider("StationExternal","1.0","Station external APK signing"){};
        station.put("Signature.SHA256withRSA",External.class.getName());
        station.put("Signature.SHA256withRSA SupportedKeyClasses",Handle.class.getName());
        Security.insertProviderAt(station,1);
        try{
            ApkSigner.SignerConfig config=new ApkSigner.SignerConfig.Builder("STATION",new Handle(),List.of(cert)).build();
            new ApkSigner.Builder(List.of(config))
                .setMinSdkVersion(26).setV1SigningEnabled(false).setV2SigningEnabled(true)
                .setV3SigningEnabled(false).setV4SigningEnabled(false)
                .setInputApk(Path.of(args[0]).toFile()).setOutputApk(output.toFile()).build().sign();
            if(answer==null)throw new SignatureException("Response required");
            System.out.println("STATION_SIGNATURE_VERIFIED "+fp);
        }catch(Exception ex){
            if(answer!=null||!Files.isRegularFile(request))throw ex;
            Files.deleteIfExists(output);
            System.out.println("STATION_REQUEST_READY "+Files.size(request));
        }
    }
}
