package phantom.overlay;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;

public final class SRTRegressionTest {
    private static final String CUE1 = "1\\n00:00:00,000 --> 00:00:01,000\\nHOME(6.0,45.0) 2024.01.02 12:00:00\\nGPS(6.0,45.0,10) BAROMETER:0\\nISO:100 Shutter:320 EV: 0 Fnum:F2.8\\n";
    private static final String CUE2 = "2\\n00:00:01,000 --> 00:00:02,000\\nHOME(6.0,45.0) 2024.01.02 12:00:01\\nGPS(6.001,45.001,12) BAROMETER:0\\nISO:200 Shutter:240 EV: 0 Fnum:F2.8";

    public static void main(String[] args) throws Exception {
        new SRT();
        Path input = Files.createTempFile("phantom-flight", ".srt");
        Files.write(input, (CUE1 + "\\n" + CUE2).getBytes(StandardCharsets.UTF_8));
        check(SRT.loadFile(input.toString()) == 2, "two cues parse without trailing blank line");
        check(SRT.getDatafromSRT()[2].getAltFloat() == 12f, "second cue altitude parsed");
        check(SRT.getExiffromSRT()[2].getISO() == 200, "camera metadata parsed");

        Files.write(input, CUE1.getBytes(StandardCharsets.UTF_8));
        check(SRT.loadFile(input.toString()) == 1, "reload parses one cue");
        check(SRT.getDatafromSRT()[2] == null, "reload clears stale cues");

        boolean malformedRejected = false;
        Files.write(input, CUE1.replace("GPS(6.0,45.0,10)", "NO_GPS").getBytes(StandardCharsets.UTF_8));
        try { SRT.loadFile(input.toString()); } catch (IOException ex) { malformedRejected = ex.getMessage().contains("Invalid GPS data"); }
        check(malformedRejected, "bad GPS cue reports a useful IOException");

        gpsElement point = new gpsElement("0", "0", "2024.01.02", "12:00:00", "0", "0", "0");
        point.setDistance(0, 180);
        check(Double.isFinite(point.getDistance()) && point.getDistance() > 20_000_000, "antipodal distance is finite");

        Files.write(input, CUE1.getBytes(StandardCharsets.UTF_8));
        SRT.loadFile(input.toString());
        SRT.getgStats().setIndex(1);
        SRT.getgStats().setFilename(input.toString());
        SRT.setStatData();
        Path gpx = input.resolveSibling("flight-é.SRT.GPX");
        SRT.convertToGPX(gpx.toString(), 1);
        String xml = new String(Files.readAllBytes(gpx), StandardCharsets.UTF_8);
        check(xml.contains("flight-é"), "GPX output is UTF-8");
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(gpx.toFile());

        Files.deleteIfExists(input);
        Files.deleteIfExists(gpx);
        System.out.println("Passed 8 regression checks.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
