package com.example.flutterstudio.projects

enum class ProjectType(val label: String) {
    FLUTTER("Flutter App"),
    DART("Dart Project")
}

enum class ProjectTemplate(
    val title: String,
    val subtitle: String,
    val type: ProjectType
) {
    COUNTER_APP(
        title = "Flutter Counter",
        subtitle = "Classic StatefulWidget counter with Material 3 theme",
        type = ProjectType.FLUTTER
    ),
    MATERIAL3_STARTER(
        title = "Material 3 Tabs",
        subtitle = "Bottom NavigationBar multi-screen Flutter starter",
        type = ProjectType.FLUTTER
    ),
    EMPTY_FLUTTER(
        title = "Empty Flutter App",
        subtitle = "Minimal MaterialApp scaffold ready for custom architecture",
        type = ProjectType.FLUTTER
    ),
    DART_CLI(
        title = "Dart CLI App",
        subtitle = "Command-line Dart executable with bin/ and lib/",
        type = ProjectType.DART
    ),
    DART_PACKAGE(
        title = "Dart Package",
        subtitle = "Reusable Dart library package with unit tests",
        type = ProjectType.DART
    )
}

data class CreateProjectRequest(
    val projectName: String,
    val packageName: String,
    val organization: String,
    val flutterVersion: String,
    val dartVersion: String,
    val parentDirectory: String,
    val projectType: ProjectType,
    val template: ProjectTemplate
)
