"""Check that every publishing task depends on the version guard, without publishing anything."""
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
VERSION = "1.2.3"

# Compares the task graph with the tasks that the publishing plugin creates today. An update of the
# plugin that renames a task fails here instead of silently disconnecting the guard.
INSPECT = """
gradle.projectsEvaluated {
    def module = rootProject.project(":xwd4j")
    def guard = module.tasks.getByName("verifyReleaseVersion")
    ["prepareMavenCentralPublishing", "enableAutomaticMavenCentralPublishing",
     "publishMavenPublicationToMavenCentralRepository"].each { name ->
        def task = module.tasks.getByName(name)
        assert task.taskDependencies.getDependencies(task).contains(guard)
    }
    def local = module.tasks.getByName("publishMavenPublicationToMavenLocal")
    assert !local.taskDependencies.getDependencies(local).contains(guard)
}
"""


def verify(*args, expected=VERSION, failure=None):
    env = os.environ.copy()
    env.pop("XWD4J_RELEASE_VERSION", None)
    if expected is not None:
        env["XWD4J_RELEASE_VERSION"] = expected
    run = subprocess.run(
        [str(ROOT / "gradlew"), "--offline", "--console=plain", "--no-configuration-cache",
         ":xwd4j:verifyReleaseVersion", *args],
        cwd=ROOT, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
    )
    if failure is None:
        if run.returncode or ":verifyReleaseVersion" not in run.stdout:
            raise AssertionError(run.stdout)
    elif not run.returncode or failure not in run.stdout:
        raise AssertionError(run.stdout)


def main():
    release = f"-Pversion={VERSION}"
    verify(release)
    verify(release, expected=None, failure="Missing or invalid XWD4J_RELEASE_VERSION")
    verify(release, expected="1.2.4", failure="Expected version 1.2.4, found 1.2.3")
    snapshot = VERSION + "-SNAPSHOT"
    verify(f"-Pversion={snapshot}", expected=snapshot,
           failure="Missing or invalid XWD4J_RELEASE_VERSION")
    with tempfile.TemporaryDirectory() as directory:
        script = Path(directory) / "inspect.gradle"
        script.write_text(INSPECT, encoding="utf-8")
        # Placeholder credentials let Gradle create the tasks. Only the guard runs.
        verify(release, "-I", str(script),
               "-PmavenCentralUsername=placeholder", "-PmavenCentralPassword=placeholder")
    print("Release guard checks passed")


if __name__ == "__main__":
    main()
