package densowave.com.DensoScannerSDK_demo;

public class NamePlateGenerator {
    // get name-plate from QR-Code data
    public static String from(String s) {
        if (s.length() >= 22) {
            //String serial = s.substring(0, 10);
            String serialPart = s.substring(10, 16);
            String deviceName = s.substring(16, 19);
            return deviceName + "-" + serialPart;
        }
        return null;
    }
}
