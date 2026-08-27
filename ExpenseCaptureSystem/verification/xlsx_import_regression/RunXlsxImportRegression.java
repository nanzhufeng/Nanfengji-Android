import com.nanzhufeng.expensecapture.data.db.ExpenseEntity;
import com.nanzhufeng.expensecapture.data.importexport.XlsxImporter;
import com.nanzhufeng.expensecapture.domain.model.EventType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class RunXlsxImportRegression {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        int fileCount = 0;
        int totalRows = 0;
        int totalRefunds = 0;
        int failedFiles = 0;

        try (Stream<Path> paths = Files.list(dir)) {
            for (Path file : paths.filter(path -> path.getFileName().toString().endsWith(".xlsx")).sorted().toList()) {
                fileCount++;
                try {
                    byte[] bytes = Files.readAllBytes(file);
                    List<ExpenseEntity> rows = XlsxImporter.INSTANCE.parseSuishouji(bytes);
                    long refunds = rows.stream().filter(row -> row.getEventType() == EventType.REFUND).count();
                    totalRows += rows.size();
                    totalRefunds += (int) refunds;
                    System.out.println(file.getFileName() + "\trows=" + rows.size() + "\trefunds=" + refunds);
                } catch (Throwable throwable) {
                    failedFiles++;
                    System.out.println(file.getFileName() + "\tERROR=" + throwable.getClass().getSimpleName() + ":" + throwable.getMessage());
                }
            }
        }

        System.out.println("TOTAL\tfiles=" + fileCount + "\trows=" + totalRows + "\trefunds=" + totalRefunds + "\tfailedFiles=" + failedFiles);
        if (failedFiles > 0) {
            System.exit(1);
        }
    }
}
