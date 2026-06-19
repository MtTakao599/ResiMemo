package com.mttakao.resimemo.data.db

import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReleaseDatabaseMigrationPolicyTest {

    @Test
    fun releaseBuild_doesNotUseDestructiveMigration() {
        assertFalse(ResiMemoDatabaseFactory.usesDestructiveMigration())
    }
}
