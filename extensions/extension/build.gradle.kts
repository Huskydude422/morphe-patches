extension { name = "extensions/extension.mpe" }

android { namespace = "app.morphe.extension.brave" }

android.defaultConfig { minSdk = 29 }


// ---------------------------------------------------------------------------
// Pinterest localization catalog (forked from the Pinterest patch set).
//
// MorpheStrings reads strings from the generated PinterestStringCatalog, built
// offline from src/main/l10n/*.json by scripts/pinterest_l10n.py. The script
// also validates that every language table has exactly the keys English has.
// ---------------------------------------------------------------------------
abstract class GeneratePinterestCatalog : DefaultTask() {
    @get:InputFile
    abstract val script: RegularFileProperty

    @get:InputDirectory
    abstract val catalog: DirectoryProperty

    @get:InputDirectory
    abstract val extensionSources: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:javax.inject.Inject
    abstract val exec: org.gradle.process.ExecOperations

    @TaskAction
    fun generate() {
        exec.exec {
            commandLine(
                if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3",
                script.get().asFile,
                "--output",
                outputDirectory.get().asFile,
            )
        }
    }
}

val generatePinterestCatalog by tasks.registering(GeneratePinterestCatalog::class) {
    script.set(rootProject.layout.projectDirectory.file("scripts/pinterest_l10n.py"))
    catalog.set(layout.projectDirectory.dir("src/main/l10n"))
    extensionSources.set(layout.projectDirectory.dir("src/main/java/app/morphe/extension/pinterest"))
    outputDirectory.set(layout.buildDirectory.dir("generated/pinterestCatalog"))
}

androidComponents.onVariants { variant ->
    variant.sources.java?.addGeneratedSourceDirectory(generatePinterestCatalog, GeneratePinterestCatalog::outputDirectory)
}
