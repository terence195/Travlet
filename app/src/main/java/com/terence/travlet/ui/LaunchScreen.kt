package com.terence.travlet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import com.terence.travlet.R

/** The Travlet logo on its blue background, shown for a moment when the app opens. */
@Composable
fun LaunchScreen() {
    Box(
        Modifier.fillMaxSize().background(colorResource(R.color.travlet_blue)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.travlet_logo),
            contentDescription = "Travlet",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth(0.62f),
        )
    }
}
