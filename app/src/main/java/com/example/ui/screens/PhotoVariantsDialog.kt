package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.local.LocalPhoto
import com.example.viewmodel.DukaanViewModel

@Composable
fun PhotoVariantsDialog(vm: DukaanViewModel,index:Int,photo:LocalPhoto,onClose:()->Unit) {
    AlertDialog(onDismissRequest=onClose,title={Text("Choose product design")},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Choose one, several, or all six local studio designs. Your original photo is retained. These are layouts, not generated AI photoshoots.")
            Button({if(vm.useAllDesigns(index))onClose()},modifier=Modifier.fillMaxWidth(),enabled=photo.variants.isNotEmpty()){Text("Use all designs")}
            photo.variants.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    pair.forEach { variant ->
                        val bitmap = remember(variant.path) { vm.workspace.bitmap(variant.path) }
                        OutlinedCard(Modifier.weight(1f)) {
                            bitmap?.let { Image(it.asImageBitmap(),variant.label,Modifier.fillMaxWidth().height(110.dp),contentScale=ContentScale.Fit) }
                            Text(variant.label,Modifier.padding(horizontal=6.dp),style=MaterialTheme.typography.labelMedium)
                            TextButton({if(vm.useVariant(index,variant))onClose()},modifier=Modifier.fillMaxWidth(),enabled=bitmap!=null){Text("Use design")}
                            TextButton({vm.addVariantToCampaign(index,variant)},modifier=Modifier.fillMaxWidth(),enabled=bitmap!=null){Text("Add another")}
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClose){Text("Close")}})
}
