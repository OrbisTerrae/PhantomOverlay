package phantom.overlay;

import java.io.IOException;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;

public final class SRTRegressionTest {
    private static final String CUE1 = "1\n00:00:00,000 --> 00:00:01,000\nHOME(6.0,45.0) 2024.01.02 12:00:00\nGPS(6.0,45.0,10) BAROMETER:0\nISO:100 Shutter:320 EV: 0 Fnum:F2.8\n";
    private static final String CUE2 = "2\n00:00:01,000 --> 00:00:02,000\nHOME(6.0,45.0) 2024.01.02 12:00:01\nGPS(6.001,45.001,12) BAROMETER:0\nISO:200 Shutter:240 EV: 0 Fnum:F2.8";

    public static void main(String[] args) throws Exception {
        SRT srt = new SRT();
        Path input = Files.createTempFile("phantom-flight", ".srt");
        Files.write(input, (CUE1 + "\n" + CUE2).getBytes(StandardCharsets.UTF_8));
        check(srt.loadFile(input.toString()) == 2, "two cues parse without trailing blank line");
        check(srt.getDatafromSRT()[2].getAltFloat() == 12f, "second cue altitude parsed");
        check(srt.getExiffromSRT()[2].getISO() == 200, "camera metadata parsed");
        SRT secondContext = new SRT();
        check(secondContext.getDatafromSRT()[1] == null && srt.getDatafromSRT()[2].getAltFloat() == 12f,
                "each SRT instance owns separate flight data");
        check(secondContext.getgStats() != srt.getgStats(), "each SRT instance owns separate statistics");

        srt.getgStats().setFilename("stable-flight");
        srt.getgStats().setIndex(2);
        srt.getgStats().setHasTemp(true);
        srt.getgStats().setTempInt(20);
        srt.getgStats().setHasHR(true);
        srt.getgStats().setHRInt(100);
        srt.setStatData();
        float generatedTemp = srt.getDatafromSRT()[2].getTempFloat();
        int generatedHeartRate = srt.getDatafromSRT()[2].getHRInt();
        double finalSpeed = srt.getgStats().getPrevHSpeed()[0];
        double finalBearing = srt.getgStats().getPreviousBearing();
        srt.setStatData();
        check(srt.getDatafromSRT()[2].getTempFloat() == generatedTemp, "generated temperature is stable");
        check(srt.getDatafromSRT()[2].getHRInt() == generatedHeartRate, "generated heart rate is stable");
        check(srt.getgStats().getPrevHSpeed()[0] == finalSpeed, "motion speed history resets for repeat calculations");
        check(srt.getgStats().getPreviousBearing() == finalBearing, "bearing history resets for repeat calculations");

        Files.write(input, CUE1.getBytes(StandardCharsets.UTF_8));
        check(srt.loadFile(input.toString()) == 1, "reload parses one cue");
        check(srt.getDatafromSRT()[2] == null, "reload clears stale cues");
        srt.getgStats().setFilename(input.toString());
        srt.getgStats().setIndex(1);
        srt.setStatData();
        Path oneCueMotion = input.resolveSibling("one-cue.Motion.fcpxml");
        srt.convertToFCPXMLMotion(oneCueMotion.toString(), 1);
        check(parseXml(oneCueMotion).getElementsByTagName("param").getLength() > 0, "Motion FCPXML exports a one-cue flight");
        Files.deleteIfExists(oneCueMotion);

        StringBuilder longFlight = new StringBuilder(CUE1.length() * 6001);
        String cueBody = CUE1.substring(CUE1.indexOf('\n') + 1);
        for (int cueNumber = 1; cueNumber <= 6001; cueNumber++) {
            if (cueNumber > 1) longFlight.append('\n');
            longFlight.append(cueNumber).append('\n').append(cueBody);
        }
        Files.write(input, longFlight.toString().getBytes(StandardCharsets.UTF_8));
        check(srt.loadFile(input.toString()) == 6001, "flight grows beyond the former 5,999 cue limit");
        check(srt.getDatafromSRT().length > 6001 && srt.getDatafromSRT()[6001] != null, "expanded cue data is retained");

        boolean malformedRejected = false;
        Files.write(input, CUE1.replace("GPS(6.0,45.0,10)", "NO_GPS").getBytes(StandardCharsets.UTF_8));
        try { srt.loadFile(input.toString()); } catch (IOException ex) { malformedRejected = ex.getMessage().contains("Invalid GPS data"); }
        check(malformedRejected, "bad GPS cue reports a useful IOException");
        check(srt.getDatafromSRT()[1] != null && srt.getExiffromSRT()[1] != null, "failed load preserves the last valid flight");

        boolean nonFiniteRejected = false;
        Files.write(input, CUE1.replace("GPS(6.0,45.0,10)", "GPS(NaN,45.0,10)").getBytes(StandardCharsets.UTF_8));
        try { srt.loadFile(input.toString()); } catch (IOException ex) { nonFiniteRejected = ex.getMessage().contains("Invalid numeric data"); }
        check(nonFiniteRejected, "non-finite GPS coordinates are rejected");

        boolean outOfRangeRejected = false;
        Files.write(input, CUE1.replace("HOME(6.0,45.0)", "HOME(100.0,45.0)").getBytes(StandardCharsets.UTF_8));
        try { srt.loadFile(input.toString()); } catch (IOException ex) { outOfRangeRejected = ex.getMessage().contains("Invalid numeric data"); }
        check(outOfRangeRejected, "out-of-range GPS coordinates are rejected");

        boolean metadataOnlyRejected = false;
        Files.write(input, CUE1.replace("HOME(6.0,45.0) 2024.01.02 12:00:00", "<font size=\"36\">FrameCnt : 1").getBytes(StandardCharsets.UTF_8));
        try { srt.loadFile(input.toString()); } catch (IOException ex) { metadataOnlyRejected = ex.getMessage().contains("camera metadata only"); }
        check(metadataOnlyRejected, "metadata-only subtitle explains missing GPS");

        gpsElement point = new gpsElement("0", "0", "2024.01.02", "12:00:00", "0", "0", "0");
        point.setDistance(0, 180);
        check(Double.isFinite(point.getDistance()) && point.getDistance() > 20_000_000, "antipodal distance is finite");

        Files.write(input, (CUE1 + "\n" + CUE2).getBytes(StandardCharsets.UTF_8));
        srt.loadFile(input.toString());
        srt.getgStats().setIndex(2);
        srt.getgStats().setFilename(input.toString());
        srt.setStatData();
        String baseName = "flight & <test>-é";
        Path gpx = input.resolveSibling(baseName + ".srt.GPX");
        srt.convertToGPX(gpx.toString(), 2);
        String xml = new String(Files.readAllBytes(gpx), StandardCharsets.UTF_8);
        check(xml.contains("flight &amp; &lt;test&gt;-é"), "GPX filename is escaped as UTF-8 XML");
        check("flight & <test>-é".equals(parseXml(gpx).getElementsByTagName("name").item(0).getTextContent()), "GPX filename round-trips through XML parsing");

        Path kml = input.resolveSibling(baseName + ".srt.kml");
        srt.convertToKML(kml.toString(), 2);
        check(parseXml(kml).getElementsByTagName("name").getLength() > 0, "KML with escaped filename is valid XML");

        Path motion = input.resolveSibling(baseName + ".srt.Motion.fcpxml");
        srt.convertToFCPXMLMotion(motion.toString(), 2);
        check(parseXml(motion).getElementsByTagName("media").item(0).getAttributes().getNamedItem("name").getNodeValue().equals(baseName), "Motion FCPXML filename round-trips through XML parsing");

        Path fcpxml = input.resolveSibling(baseName + ".srt.text.fcpxml");
        srt.getgStats().setFCPXMLstandalone(false);
        srt.convertToFCPXMLText(fcpxml.toString(), 2);
        check(parseXml(fcpxml).getDocumentElement() != null, "FCPXML with escaped filename is valid XML");

        Path batchSourceOne = Files.createTempDirectory("phantom-source-one").resolve("duplicate.srt");
        Path batchSourceTwo = Files.createTempDirectory("phantom-source-two").resolve("duplicate.srt");
        Path batchInvalid = Files.createTempFile("phantom-invalid", ".srt");
        Path batchOutput = Files.createTempDirectory("phantom-batch-output");
        Files.write(batchSourceOne, (CUE1 + "\n" + CUE2).getBytes(StandardCharsets.UTF_8));
        Files.write(batchSourceTwo, (CUE1 + "\n" + CUE2).getBytes(StandardCharsets.UTF_8));
        Files.write(batchInvalid, "not a DJI flight subtitle".getBytes(StandardCharsets.UTF_8));
        java.util.List<String> progressEvents = new java.util.ArrayList<>();
        java.util.List<BatchExportService.FileResult> batchResults = new BatchExportService().exportFiles(
                new File[]{batchSourceOne.toFile(), batchSourceTwo.toFile(), batchInvalid.toFile()},
                batchOutput.toFile(), true, true, true,
                (completed, total, fileName) -> progressEvents.add(completed + "/" + total + ":" + fileName));
        check(batchResults.size() == 3, "batch exporter returns one result per input");
        check(progressEvents.size() == 6 && progressEvents.get(0).startsWith("0/3:")
                && progressEvents.get(progressEvents.size() - 1).startsWith("3/3:"), "batch progress reports file starts and completions");
        check(batchResults.get(0).isSuccessful() && batchResults.get(1).isSuccessful(), "valid inputs export despite a later invalid file");
        check(batchResults.get(0).getOutputs().get(0).contains("1_duplicate.srt")
                && batchResults.get(1).getOutputs().get(0).contains("2_duplicate.srt"), "duplicate basenames receive distinct output names");
        check(batchResults.get(2).getLoadError() != null, "batch exporter records malformed input failure");
        for (BatchExportService.FileResult result : batchResults.subList(0, 2)) {
            for (String output : result.getOutputs()) {
                Path exported = batchOutput.resolve(output.substring(output.indexOf(": ") + 2));
                check(Files.exists(exported), "batch output is written to the chosen folder");
                parseXml(exported);
                Files.deleteIfExists(exported);
            }
        }

        String flatAltitude = CUE1.replace("GPS(6.0,45.0,10)", "GPS(6.0,45.0,0)")
                + "\n" + CUE2.replace("GPS(6.001,45.001,12)", "GPS(6.001,45.001,0)");
        Files.write(input, flatAltitude.getBytes(StandardCharsets.UTF_8));
        srt.loadFile(input.toString());
        srt.getgStats().setFilename(input.toString());
        srt.getgStats().setIndex(2);
        srt.setStatData();
        check(srt.getgStats().getMaxAltFloat() == 0f, "flat flight altitude range is represented as zero");
        Path flatMotion = input.resolveSibling("flat.Motion.fcpxml");
        srt.convertToFCPXMLMotion(flatMotion.toString(), 2);
        check(!Files.readString(flatMotion).contains("NaN"), "Motion FCPXML avoids NaN altitude values");
        parseXml(flatMotion);
        Files.deleteIfExists(flatMotion);
        Path flatText = input.resolveSibling("flat.text.fcpxml");
        srt.convertToFCPXMLText(flatText.toString(), 2);
        check(!Files.readString(flatText).contains("NaN"), "Text FCPXML avoids NaN altitude values");
        parseXml(flatText);
        Files.deleteIfExists(flatText);

        Files.deleteIfExists(input);
        Files.deleteIfExists(gpx);
        Files.deleteIfExists(kml);
        Files.deleteIfExists(motion);
        Files.deleteIfExists(fcpxml);
        Files.deleteIfExists(batchSourceOne);
        Files.deleteIfExists(batchSourceTwo);
        Files.deleteIfExists(batchSourceOne.getParent());
        Files.deleteIfExists(batchSourceTwo.getParent());
        Files.deleteIfExists(batchInvalid);
        Files.deleteIfExists(batchOutput);
        System.out.println("Passed 39 regression checks.");
    }

    private static org.w3c.dom.Document parseXml(Path path) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
