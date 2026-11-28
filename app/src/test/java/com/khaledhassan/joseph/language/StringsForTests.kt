package com.khaledhassan.joseph.language

import org.robolectric.RuntimeEnvironment
import org.robolectric.pluginapi.TestEnvironmentLifecyclePlugin

/**
 * Gives every Robolectric test the app's English words. The tests run under the
 * plain Application, so JemRecApp never calls [Strings.init]; this does it for
 * them, at the start of each test, and the words are read once the test's
 * Application is there.
 */
class StringsForTests : TestEnvironmentLifecyclePlugin {
    override fun onSetupApplicationState() {
        Strings.useForTest { RuntimeEnvironment.getApplication() }
    }
}
