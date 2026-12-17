import java.nio.file.Path;
import java.util.Arrays;
import net.fabricmc.tinyremapper.*;
import net.fabricmc.tinyremapper.extension.mixin.MixinExtension;

// Remaps mod bytecode AND Mixin @Inject/@Shadow references from Yarn named to intermediary.
public class RemapMod {
    public static void main(String[] args) throws Exception {
        var remapper = TinyRemapper.newRemapper()
            .withMappings(TinyUtils.createTinyMappingProvider(Path.of(args[2]), "named", "intermediary"))
            .extension(new MixinExtension()).build();
        try (var output = new OutputConsumerPath.Builder(Path.of(args[1])).build()) {
            remapper.readClassPath(Arrays.stream(args).skip(3).map(Path::of).toArray(Path[]::new));
            remapper.readInputs(Path.of(args[0]));
            remapper.apply(output);
        } finally {
            remapper.finish();
        }
    }
}
