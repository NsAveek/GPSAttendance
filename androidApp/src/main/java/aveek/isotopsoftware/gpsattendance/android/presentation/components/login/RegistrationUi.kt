package aveek.isotopsoftware.gpsattendance.android.presentation.components.login

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import aveek.isotopsoftware.gpsattendance.android.R
import aveek.isotopsoftware.gpsattendance.android.presentation.components.compose.CustomTopAppBar
import aveek.isotopsoftware.gpsattendance.common.DimensionTokens
import androidx.compose.ui.res.stringResource


@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun RegistrationScreen(
    modifier: Modifier,
    onRegistrationTabClick: () -> Unit,
    onLoginClick: () -> Unit
) {
    Scaffold(
        topBar = {
            CustomTopAppBar(title = stringResource(R.string.registration_title), centerAligned = true)
        }
    ) {
        Box(
            modifier = Modifier
                .padding(40.dp)
                .fillMaxSize(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Text(
                        text = stringResource(R.string.registration_greeting),
                        style = MaterialTheme.typography.displayMedium,
                        modifier = Modifier.padding(top = dimensionResource(id = R.dimen.padding_small))
                    )
                }
                Spacer(modifier = modifier.size(DimensionTokens.dimension16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    TextField(
                        value = stringResource(R.string.registration_email_hint),
                        label = { Text(stringResource(R.string.registration_email)) },
                        onValueChange = {},
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .fillMaxWidth()
                    )

                    Spacer(modifier = modifier.size(DimensionTokens.dimension16.dp))

                    TextField(
                        value = "*******",
                        label = { Text(stringResource(R.string.registration_password)) },
                        onValueChange = {},
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    Spacer(modifier = modifier.size(DimensionTokens.dimension16.dp))

                    TextField(
                        value = "*******",
                        label = { Text(stringResource(R.string.registration_repeat_password)) },
                        onValueChange = {},
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    Spacer(modifier = modifier.size(DimensionTokens.dimension16.dp))

                    Row() {
                        Button(
                            onClick = { onRegistrationTabClick.invoke() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(text = stringResource(R.string.registration_register))
                        }
                    }
                    Spacer(modifier = modifier.size(DimensionTokens.dimension32.dp))

                    Text(text = stringResource(R.string.registration_have_account))
                    Spacer(modifier = modifier.size(DimensionTokens.dimension8.dp))

                    Text(text = stringResource(R.string.registration_sign_in_here), Modifier.clickable {
                        onLoginClick.invoke()
                    })
                }
            }
            Text(
                text = stringResource(R.string.common_powered_by),
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}