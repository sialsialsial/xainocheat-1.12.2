# XainoCheat

\<img width="134" height="134" alt="XainoCheat logo" src="[https://github.com/user-attachments/assets/30313205-a823-4b69-a89c-cb40993ab91a](https://github.com/user-attachments/assets/30313205-a823-4b69-a89c-cb40993ab91a)" />

## Development

### Requirements

- Git
- JDK 8
- IntelliJ IDEA or Visual Studio Code

**Project uses:**

- Minecraft 1.12.2
- Forge 1.12.2 (14.23.5.2860)
- ForgeGradle 5.1.x
- Gradle 7.6.1
- Sponge Mixin 0.8.5
- MixinGradle 0.7-SNAPSHOT
- Java 8 Toolchain

**JDK 8 is the project's Java toolchain and is used by the GitHub Actions build.** JDK 8 is recommended for local development.

Make sure JDK 8 is installed and detected by Gradle.

### Getting source code

Clone the repository:

```bash
git clone https://github.com/sialsialsial/xainocheat-1.12.2.git
cd xainocheat-1.12.2
```

You can also download the repository as a ZIP archive and extract it.

Open the `xainocheat-1.12.2` folder. This is the main project directory.

### IDE setup

**IntelliJ IDEA**

1. Open IntelliJ IDEA.
2. Select `Open`.
3. Select the `xainocheat-1.12.2` folder.
4. Import the project as a Gradle project.
5. Wait for Gradle sync to finish.
6. Open Gradle settings.
7. Set Gradle JVM to JDK 8.

**Visual Studio Code**

1. Install Visual Studio Code.
2. Install `Extension Pack for Java`.
3. Install `Gradle for Java`.
4. Open the `xainocheat-1.12.2` folder.
5. Wait for the project to load.
6. Make sure Gradle uses JDK 8.

Other text editors can be used to edit the source code, but IntelliJ IDEA and VS Code are recommended.

### Project structure

**Main source code:**

`src/main/java/com/github/sialsialsial/xainocheat/`

- `XainoCheatMain.java` — Main mod class and initialization, registers ClickGui.java to Forge Event Bus, also, have AS IS disclaimer.
- `ClickGui.java` — ClickGUI, all modules and binds.
- `PacketEvent.java` — Packet event class, required for blink module.
- `mixin/MixinNetworkManager.java` — NetworkManager mixin.

**Resources:**

`src/main/resources/`

- `META-INF/accesstransformer.cfg`
- `assets/xainocheat/modmenuicon.png`
- `icon.jpg`
- `mcmod.info`
- `mixins.xainocheat.json`
- `pack.mcmeta`

**Build configuration:**

- `build.gradle`
- `gradle.properties`
- `gradle/wrapper/`
- `gradlew`
- `gradlew.bat`

### Building

The Gradle Wrapper is already included, so you don't need to install Gradle manually.

Open a terminal in the project directory.

**Windows CMD:**

```bash
gradlew.bat build
```

**Windows PowerShell:**

```powershell
.\gradlew.bat build
```

**Linux / macOS:**

```bash
./gradlew build
```

After a successful build, the mod JAR will be located in:

`build/libs/`

### Running development client

To start the Minecraft development client, run:

**Windows CMD:**

```bash
gradlew.bat runClient
```

**Windows PowerShell:**

```powershell
.\gradlew.bat runClient
```

**Linux / macOS:**

```bash
./gradlew runClient
```

This starts the configured Forge 1.12.2 development client.

The development client uses the `run/` directory.

### GitHub Actions

The repository includes a GitHub Actions workflow.

It runs on:

- Pushes to `trunk`, `main` or `master`
- Pull requests

The workflow uses Zulu JDK 8 and runs:

```bash
./gradlew build
```

The workflow uploads build JAR files as an artifact named `mod-build`.

**To download it:**

1. Open the repository on GitHub.
2. Go to `Actions`.
3. Select a workflow run.
4. Find the `Artifacts` section.
5. Download `mod-build`.

These are CI artifacts, not GitHub Releases.

## License

This project is licensed under the MIT License.

See [LICENSE.md](LICENSE.md) for more information.

