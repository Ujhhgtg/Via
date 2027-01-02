package dev.ujhhgtg.via.ui

import android.Manifest.permission.CAMERA
import android.Manifest.permission.MODIFY_AUDIO_SETTINGS
import android.Manifest.permission.RECORD_AUDIO
import dev.ujhhgtg.via.engine.MediaPermissionRequest.Resource
import org.junit.Assert.assertEquals
import org.junit.Test

class WebsitePermissionsTest {
    @Test fun changingAudioSettingsDoesNotGrantRecording() {
        val resources = setOf(Resource.AUDIO_CAPTURE, Resource.VIDEO_CAPTURE)
        val granted = setOf(CAMERA, MODIFY_AUDIO_SETTINGS)
        assertEquals(setOf(Resource.VIDEO_CAPTURE), WebsitePermissions.grantedResources(resources, granted::contains))
    }

    @Test fun onlySelectedResourcesWithRuntimePermissionAreReturned() {
        val selected = setOf(Resource.AUDIO_CAPTURE, Resource.PROTECTED_MEDIA)
        assertEquals(selected, WebsitePermissions.grantedResources(selected, setOf(RECORD_AUDIO, CAMERA)::contains))
        assertEquals(setOf(Resource.PROTECTED_MEDIA), WebsitePermissions.grantedResources(selected) { false })
    }
}
