import dev.stageflow.security.Totp;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public class OfflineTotpCheck {
  public static void main(String[] args) {
    byte[] key = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    long[] times = {59, 1111111109L, 1111111111L, 1234567890L, 2000000000L, 20000000000L};
    String[] expected = {"94287082", "07081804", "14050471", "89005924", "69279037", "65353130"};
    int n=0;
    for(int i=0;i<times.length;i++){ if(!Totp.code(key,times[i]/30,8).equals(expected[i])) throw new AssertionError(i); n++; }
    if(!Arrays.equals(Totp.decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"),key)) throw new AssertionError("base32"); n++;
    for(long offset=-1;offset<=1;offset++){if(Totp.match(key,Totp.code(key,100+offset,6),3000)!=100+offset)throw new AssertionError("window"); n++;}
    for(String invalid:new String[]{null,"", "abc123", "1234567"}) {if(Totp.match(key,invalid,3000)!=-1)throw new AssertionError("input");n++;}
    if(Totp.match(key,Totp.code(key,90,6),3000)!=-1)throw new AssertionError("expired"); n++;
    System.out.println(n+" TOTP assertions passed (RFC 6238 SHA-1 reference vectors + validation/window; no Spring or database)");
  }
}
