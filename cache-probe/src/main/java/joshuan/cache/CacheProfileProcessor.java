package joshuan.cache;

import java.io.IOException;
import java.io.Writer;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

@SupportedAnnotationTypes("joshuan.cache.GenerateCacheProfile")
@SupportedSourceVersion(SourceVersion.RELEASE_21)
public class CacheProfileProcessor extends AbstractProcessor {

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (annotations.isEmpty()) {
            return false;
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(GenerateCacheProfile.class)) {
            GenerateCacheProfile request = element.getAnnotation(GenerateCacheProfile.class);
            try {
                CacheTopology topology = CacheTopology.discover();
                writeProfile(request, topology, element);
            } catch (IOException | RuntimeException ex) {
                processingEnv.getMessager().printMessage(
                        Diagnostic.Kind.ERROR,
                        "Cache discovery failed: " + ex.getMessage(),
                        element);
            }
        }
        return true;
    }

    private void writeProfile(GenerateCacheProfile request, CacheTopology topology, Element origin)
            throws IOException {
        String qualifiedName = request.packageName() + "." + request.className();
        JavaFileObject file = processingEnv.getFiler().createSourceFile(qualifiedName, origin);
        try (Writer writer = file.openWriter()) {
            writer.write("""
                    // Generated at compile time from the Linux sysfs cache topology.
                    package %s;

                    public final class %s {
                        public static final int CACHE_LINE_BYTES = %d;
                        public static final int L1D_BYTES = %d;
                        public static final int L1I_BYTES = %d;
                        public static final int L2_BYTES = %d;
                        public static final int L3_BYTES = %d;

                        private %s() {
                        }
                    }
                    """.formatted(
                    request.packageName(),
                    request.className(),
                    topology.lineBytes(),
                    topology.l1dBytes(),
                    topology.l1iBytes(),
                    topology.l2Bytes(),
                    topology.l3Bytes(),
                    request.className()));
        }
    }
}
