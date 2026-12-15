package phantom.overlay;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Runs a multi-file export without depending on Swing components. */
public final class BatchExportService {
    private final SRT srt;

    public BatchExportService() {
        this(new SRT());
    }

    public BatchExportService(SRT srt) {
        this.srt = srt;
    }

    @FunctionalInterface
    public interface ProgressListener {
        void onProgress(int completed, int total, String fileName);
    }

    public static final class FileResult {
        private final File source;
        private final List<String> outputs = new ArrayList<>();
        private final List<String> errors = new ArrayList<>();
        private String loadError;

        private FileResult(File source) {
            this.source = source;
        }

        public File getSource() { return source; }
        public List<String> getOutputs() { return outputs; }
        public List<String> getErrors() { return errors; }
        public String getLoadError() { return loadError; }
        public boolean isSuccessful() { return loadError == null && errors.isEmpty() && !outputs.isEmpty(); }
        public boolean wrote(String format) { return outputs.stream().anyMatch(path -> path.startsWith(format + ":")); }
        public boolean failed(String format) { return errors.stream().anyMatch(error -> error.startsWith(format + ":")); }

        public String describe() {
            if (loadError != null) return source.getName() + ": load failed — " + loadError;
            List<String> details = new ArrayList<>(outputs);
            details.addAll(errors);
            return source.getName() + ": " + String.join(", ", details);
        }
    }

    public List<FileResult> exportFiles(File[] sources, File outputDirectory,
            boolean exportGpx, boolean exportKml, boolean exportFcpxml) {
        return exportFiles(sources, outputDirectory, exportGpx, exportKml, exportFcpxml, (completed, total, fileName) -> { });
    }

    public List<FileResult> exportFiles(File[] sources, File outputDirectory,
            boolean exportGpx, boolean exportKml, boolean exportFcpxml, ProgressListener progressListener) {
        List<FileResult> results = new ArrayList<>();
        for (int i = 0; i < sources.length; i++) {
            File source = sources[i];
            FileResult result = new FileResult(source);
            results.add(result);
            progressListener.onProgress(i, sources.length, source.getName());
            int cueCount;
            String sourcePath;
            try {
                sourcePath = source.getCanonicalPath();
                cueCount = srt.loadFile(sourcePath);
            } catch (IOException error) {
                result.loadError = error.getMessage();
                progressListener.onProgress(i + 1, sources.length, source.getName());
                continue;
            }

            srt.getgStats().setFilename(sourcePath);
            srt.getgStats().setIndex(cueCount);
            srt.getgStats().setFCPXMLstandalone(false);
            srt.setStatData();

            String baseName = source.getName();
            if (outputDirectory != null && hasDuplicateName(sources, baseName)) {
                baseName = (i + 1) + "_" + baseName;
            }
            File directory = outputDirectory == null ? source.getAbsoluteFile().getParentFile() : outputDirectory;
            if (exportGpx) export(result, "GPX", new File(directory, baseName + ".GPX"), cueCount, 0);
            if (exportKml) export(result, "KML", new File(directory, baseName + ".kml"), cueCount, 1);
            if (exportFcpxml) export(result, "FCPXML", new File(directory, baseName + ".text.fcpxml"), cueCount, 2);
            progressListener.onProgress(i + 1, sources.length, source.getName());
        }
        return results;
    }

    private boolean hasDuplicateName(File[] sources, String name) {
        int matches = 0;
        for (File source : sources) {
            if (source.getName().equalsIgnoreCase(name) && ++matches > 1) return true;
        }
        return false;
    }

    private void export(FileResult result, String format, File target, int count, int kind) {
        try {
            if (kind == 0) srt.convertToGPX(target.getPath(), count);
            else if (kind == 1) srt.convertToKML(target.getPath(), count);
            else srt.convertToFCPXMLText(target.getPath(), count);
            result.outputs.add(format + ": " + target.getName());
        } catch (IOException error) {
            result.errors.add(format + ": failed — " + error.getMessage());
        }
    }
}
