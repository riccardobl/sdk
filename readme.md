# jMonkeyEngine Software Development Kit (SDK) [![Build Status](https://github.com/jMonkeyEngine/sdk/actions/workflows/gradle.yml/badge.svg)](../../actions)

Welcome to the repository of the jMonkeyEngine Software Development Kit (SDK).
This SDK simplifies developing 3D Applications with the jMonkeyEngine (jME). It contains everything ever needed to develop a full application.  
  
Our SDK (or jmonkeyplatform) is based on the Netbeans IDE but includes additional features like:
-  A Scene Editor (SceneExplorer: Preview your scene, adjust all positions, add `Controls` and `AppStates` (WYSIWYG) and then just save the scene)

-  A Material Editor

-  A Filter Editor (combine multiple filters and just load them in-game)

-  Bundled JDK for each platform (so you don't need to install java first)

It is important to know that the SDK is not coupled with the engine itself, so if you have issues which are unrelated to the IDE, report them [here](https://github.com/jMonkeyEngine/jmonkeyengine).
This however also means, that the SDK can have a different pace than the engine but you can nonetheless work on a different engine version than the one which is bundled. For your own projects, you should consider using Gradle build system which also gives you flexibility on choosing any jMonkeyEngine version. More on this later.

## Getting Started / Downloading the SDK
Just have a look at our [releases](https://github.com/jMonkeyEngine/sdk/releases) section.
There you can download the version you desire. The SDK will generally follow the convention that it's version number is lined up with the matching engine version
plus some suffixes for different SDK releases on the same engine version.

There are multiple files from which you can choose:  
You can take the platform agnostic `jmonkeyplatform.zip` which contains the full SDK able to be run on "any" (64-bit) platform (Windows, Mac OS, Linux) however it lacks the JDK.  
Thus the prefered download is `jmonkeyplatform-windows-x64.exe` which essentially __is__ `jmonkeyplatform.zip` and the correct version of the JDK.

After the SDK is up and running. A good starting point is to look at the jME examples. Under *File | New project | JME3 Tests* you can create a new project, populated with the jME build in examples. You can freely mess around with these and try out stuff. Your changes can always be reverted by simply creating a new *JME3 Tests* project. Once you are all comfortable and ready to embark on your own exciting journey, *File | New project | Basic game (with Gradle)* is the recommended starting point.

## Building the SDK
Use **JDK 25** and the checked-in Gradle wrapper. This branch builds the SDK with Apache NetBeans 32, jMonkeyEngine 3.10.0-stable and LWJGL 3. Run these commands from the repository root. On Windows, replace `./gradlew` with `gradlew.bat`.

| Command | Purpose |
| --- | --- |
| `./gradlew buildSdk` | Download the platform and libraries, generate the project descriptors and build the module suite. |
| `./gradlew buildSdk -PportableInitializer` | Bundle the WebView for Windows x64, Linux x64 and arm64, and macOS Intel and Apple silicon. The default build includes the host runtime only. |
| `./gradlew run` | Build and launch the SDK with a development profile. |
| `./gradlew editorGraphicsSmoke` | Render a red box, resize the AWT viewport, change the box to green, verify framebuffer pixels and shut down. |

The graphics check requires an interactive desktop and OpenGL. On Linux without a display, run `LIBGL_ALWAYS_SOFTWARE=true xvfb-run -a ./gradlew editorGraphicsSmoke` with Xvfb and Mesa installed. This checks software rendering and does not measure graphics hardware performance.

The Material Editor retains the **Editor** and **Source** tabs. Use **Find parameter** to narrow the three property groups. Turn off **save immediately** to try changes in memory. A valid source edit updates the preview and controls. Save explicitly to write your changes. The filter explorer exposes numeric controls below the selected filter. Its eye button previews the stack in the scene viewer.

## Starting a game with the Initializer

Choose **File > New Project > JME3 > jMonkeyEngine Initializer**. Select the game settings and target platforms, check the parent folder with **Location…** and click **Finish**. The wizard runs the bundled [Initializer](https://jmonkeyengine.org/start/) in a local WebView and extracts the result into a new folder. It refuses to overwrite an existing folder.

**Trust and load Gradle** allows NetBeans to execute the generated Gradle scripts and download missing dependencies. Review the selected libraries before proceeding. The SDK prepares the root project first and asks NetBeans to load its modules before opening them. The first run can take several minutes. If setup fails, the extracted project is retained. Use **Resolve Project Problems** to retry the priming build.

For offline creation, clear **Trust and load Gradle**. The form, built-in options and project template work without a network connection. The online community catalog and uncached build dependencies still require a connection. **Import ZIP…** also opens just the root project and leaves Gradle setup to you. Review imported scripts before trusting a project.

### Updating the bundled Initializer

The SDK build runs `downloadInitializer` to fetch the files listed in `gradle/initializer.sha256`. The bridge packages the verified web assets, configuration and game template. To update the snapshot, review the upstream release and update the paths and hashes together. Rerun `./gradlew downloadInitializer` to verify them. With a matching distribution on disk, use `./gradlew downloadInitializer --offline -PinitializerDist=/path/to/dist`. A full offline SDK build also needs all other build dependencies cached.

## Creating and grouping scene objects

Right-click a writable folder in **Project Assets** to create a **New Scene…** (`.j3o`) or **New Material…** (`.j3m`). In **Scene Explorer**, right-click a node and choose **Add Spatial** to add a **Node**, **Instanced Node** or **Batch Node**.

To group existing objects, start with editable geometries under the same parent.

- Right-click a geometry and choose **Select Matching Geometries** to select compatible copies. Choose **Group as Instances** for identical static meshes with matching materials that support `UseInstancing`.
- Select two or more compatible static triangle meshes and choose **Group as Batch**. They can have different shapes if their materials and buffer layouts match.
- Look for cyan **[INST]** and amber **[BATCH]** labels on groups and members. The original objects stay editable. One undo restores their order, meshes and materials.

The first time you create a group, the SDK asks to add `com/jme3/sdk/SceneGroup.java` to the game's Java sources. Keep that file with every project that loads the scene. It needs only `jme3-core`. Load the scene as usual with `assetManager.loadModel(...)` and attach it to the scene graph.

A temporary control builds compatible groups on the first logical update after loading and then removes itself. Direct additions and removals schedule another update. Multiple requests before the next update share one rebuild. On the game update thread, call `group.beginEdit()` before changing meshes, materials or nested children. This releases generated geometry and schedules regrouping. Use `group.requestRefresh()` after changes such as adjusting batch hints. Ordinary transform changes need neither call.

## Transforming several objects

With the selection tool active, right-click an object in the viewport. Hold **Ctrl** or **Command** while right-clicking to add or remove objects. The first object sets the active orientation. Selecting both a parent and its child transforms the subtree once. The Utilities header shows the count.

Use the gizmos or **G**, **R** and **S** to move, rotate and scale. Press **Esc** to cancel a keyboard gesture. For an exact rotation, type **R**, an axis and the angle in degrees, then press **Enter**. For scale, enter a factor. Each gesture creates one undo step.

Right-click **Snap to Grid**, **Rotate** or **Scale** to choose the selection center, first object, 3D cursor or individual origins as the pivot. Use the same menu to set translation, angle and scale increments. The grid toggle enables snapping. Nonuniform group scaling changes the spacing in the first object's coordinate system and scales each object's local axes.

## Browsing assets and linking models

Select the project label in **Asset Browser**. Use **Ctrl+F** or **Command+F** to search and **Esc** to clear the filter. Combine path fragments with filters such as `type:model ext:glb ship` or `type:texture stone`. The browser displays the file name and retains the full path for drag-and-drop. Right-click a thumbnail and choose **Refresh** to regenerate it.

Use **Link in SceneComposer** to create an `AssetLinkNode`. Right-click the link in Scene Explorer and choose **Instance Material…**. Check the properties to override, then confirm to apply them together. For example, set **BaseColor**, **Roughness** and **Metallic** for one copy of a PBR model. One undo restores the previous settings.

The available fields depend on the material definitions under the link. An override applies to every matching material in that instance. Uncheck a field to inherit it again or choose **Inherit all** to reset the exposed fields. Custom and disabled overrides remain intact. Lighting materials need **UseMaterialColors** enabled for diffuse color edits.

**Reload Linked Models** reads the referenced files again and preserves the link's transform and material overrides. Save changes to the source file first. The scene stores the model keys and local overrides using standard jME classes. Keep the referenced files in the game's assets.

## Previewing physics in Scene Composer

1. Select an editable spatial and use **add collision shape**. Leave **dynamic** unchecked for a static body or enter a positive mass for a moving one. Undo restores the previous control and its position in the control list.
2. Select the rigid body control in Scene Explorer. Open **Collision Shape** in its properties to choose a box, sphere or capsule. Box dimensions are half extents. A capsule's height describes the cylindrical section. Existing mesh and compound shapes are kept until you explicitly choose a replacement.
3. Select two spatials with enabled rigid bodies, or their two rigid body controls. Right-click and choose **Physics Joints…**. At least one body must be dynamic and both must use world coordinates. The initial pivot is halfway between their physics positions. Adjust it to the point where they should connect.
4. Choose **Hinge** for rotation around a world axis with limits in degrees, **Ball and socket** for a shared pivot with free rotation, **Slider** for travel along one axis in scene units or **Fixed** to lock the relative pose. **Six degrees of freedom** sets separate minimum and maximum translations and angles around X, Y and Z. The frames initially follow world axes. Enter two zeros to lock one axis. Reopen **Physics Joints…** on the same pair to inspect or remove a joint. To change its settings, remove it and create another. Both operations support undo and redo. Remove the joint before deleting or replacing either body.
5. For **Hinge** and **Slider**, enable **Motor** to set a signed target speed. The hinge takes degrees per second and a maximum impulse. The slider takes units per second and a maximum force.
6. Press **Play** to simulate a copy of the scene. Toggle **Wireframe** to inspect collision shapes, body axes and joint pivots. **Stop** returns to the editing scene. Saving during preview writes the editing scene. Restart the preview to see new edits. Controls in the scene need to support jME cloning.

### Loading the jointed scene in a game

The SDK stores the native Minie joints in the `.j3o`. Use a compatible Minie version in the game. With Minie 9.0.3, `space.addAll(scene)` registers the controls. Register the constraints once after adding the bodies. Run this on the physics thread with the scene's `PhysicsSpace` and keep the returned cleanup action. Call it when unloading the scene on the same thread.

```java
static Runnable registerPhysics(com.jme3.scene.Spatial scene, com.jme3.bullet.PhysicsSpace space) {
    space.addAll(scene);
    var added = new java.util.ArrayList<com.jme3.bullet.joints.Constraint>();
    scene.depthFirstTraversal(spatial -> {
        var body = spatial.getControl(com.jme3.bullet.control.RigidBodyControl.class);
        if (body == null || body.getPhysicsSpace() != space) {
            return;
        }
        for (var joint : body.listJoints()) {
            if (joint instanceof com.jme3.bullet.joints.Constraint
                    && joint.getPhysicsSpace() == null
                    && (joint.getBodyA() == null || space.contains(joint.getBodyA()))
                    && (joint.getBodyB() == null || space.contains(joint.getBodyB()))) {
                space.addJoint(joint);
                added.add((com.jme3.bullet.joints.Constraint) joint);
            }
        }
    });

    return () -> {
        added.forEach(space::removeJoint);
        space.removeAll(scene);
    };
}
```

## Saving terrain edits

Right-click the texture paint tool to set the hardness of the brush. The layer number identifies the shader slot and alpha-map channel, even when the table has gaps. Use a positive texture scale. With `PBRTerrain.j3md`, edit roughness and metallic values from 0 to 1 in the table. These controls support separate 2D textures.

With `AdvancedPBRTerrain.j3md`, choose existing array slices in the **Albedo**, **Normal** and **Packed** columns. A slice number is independent of the paint layer. Several layers can share one albedo and use different scales, surface values and triplanar settings. Choose **None** to clear an optional map. The packed array stores metallic, roughness, ambient occlusion and emissive intensity. Compressed images may show only the slice number. The table does not build new texture arrays.

Sculpting and painting share the scene's save action. Switching between Terrain Editor and Scene Composer keeps pending edits. Painting writes the affected PNG alpha maps in the project's assets folder. If a map cannot be written, the scene stays modified so you can correct the path or file permissions and retry. Each map is replaced separately. Keep the scene and its referenced textures together in version control.

## Building installers

Build on the target operating system with JDK 25, Ant, Bash, curl, unzip and Python 3. Windows uses Git Bash and Inno Setup 6 with `ISCC.exe` on PATH. Linux packaging needs `dpkg-deb` and `fakeroot`. On macOS, install the Swift and `pkgbuild` tools.

From the repository root, build a portable ZIP and run NBPackage. This example targets Linux x64 and uses a sample release tag.

```bash
./gradlew buildSdk -PportableInitializer -Ptag_name=v3.10.0
./gradlew overrideHarness -Ptag_name=v3.10.0
ant -Dpack200.enabled=false set-spec-version build-zip unset-spec-version
bash installers/prepare-installers.sh
bash installers/download-jdks.sh Linux X64
bash installers/build-installers.sh v3.10.0 Linux X64
```

Use the same platform and architecture in both installer commands. Supported combinations are `Windows X64`, `Linux X64`, `Linux ARM64`, `macOS X64` and `macOS ARM64`. The scripts check the NBPackage and Temurin downloads, then check the ZIP for JavaFX and LWJGL 3 libraries for the target. Find the native installer in `dist/installers/`. Local packages are unsigned unless you configure signing.

## Debugging in NetBeans

Open the SDK suite in the IDE under `netbeans/` to work with its individual modules.

The build verifies the SHA-512 digest of the downloaded NetBeans archive. If `netbeans/` contains a previous platform release, move it aside and rerun the build. The build reuses an existing NetBeans 32 platform.

## Developing/Contributing
First of all, I suggest you to take a look at [docs/](https://github.com/jMonkeyEngine/sdk/tree/master/docs). Those docs are a loose collection of things I came across during development, but they prevent you from re-doing the same experiences. 
Other than that, `Netbeans Platform` is your google keyword for any NB related issues.
Basically the only tricky thing is how we handle custom entries in the SceneExplorer. This is called the Netbeans Nodes API and is somewhat unintuitive.
Just take a look at the `Motion Event Pull Request`, which should've been added around `March 2016`, there you can see what was needed to add MotionEvents to the SDK.

Other than that, we are more than happy to help, even if your addition is incomplete. Make sure you use the Netbeans formatting, obvious variable naming and commented and especially documented code, though.
If you think you've encountered a bug in the SDK, please open an issue to let the developers know or post [on the hub](https://hub.jmonkeyengine.org) using the `Troubleshooting | jmonkeyplatform` category.
