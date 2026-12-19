package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage

@Composable
internal fun SelectedImagesPanel(
    images: List<StoredGeminiImage>,
    imageStore: GeminiImageAttachmentStore,
    onRemove: (index: Int, image: StoredGeminiImage) -> Unit
) {
    if (images.isNotEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Images to send", style = MaterialTheme.typography.titleSmall)
                images.forEachIndexed { index, image ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageAttachmentThumbnail(image, imageStore)
                        Text(
                            image.displayName + " · " + formatBytes(image.sizeBytes),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRemove(index, image) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}
