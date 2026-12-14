package com.example.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun KrisCamOwnerNotice(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Autorstwo i zasady korzystania") },
    text = {
      Text(
        "KRIS CAM UNIVERSAL PL\n\n" +
          "Autor i osoba odpowiedzialna za projekt: KRZYSZTOF KAMIL BUDZISZEWSKI.\n\n" +
          "Własny, chroniony prawem wkład twórczy w projekt należy do autora zgodnie z właściwymi przepisami. " +
          "Biblioteki, frameworki i inne komponenty zewnętrzne pozostają objęte licencjami ich odpowiednich twórców.\n\n" +
          "Bez odrębnej zgody uprawnionego nie wolno przedstawiać cudzego wkładu jako własnego ani usuwać informacji o autorstwie w celu wprowadzenia innych w błąd. " +
          "Ta informacja nie udziela licencji na kopiowanie, dystrybucję, modyfikowanie ani komercyjne wykorzystywanie elementów, do których prawa przysługują autorowi. " +
          "Bezwzględnie obowiązujące prawa użytkownika pozostają nienaruszone.\n\n" +
          "Oficjalne wydania rozpoznaje się po repozytorium, tagu, commicie, sumie SHA-256 i certyfikacie podpisu APK. " +
          "Zmodyfikowana kopia nie jest automatycznie oficjalnym wydaniem autora.\n\n" +
          "Pełny tekst zasad znajduje się w dokumentacji projektu w repozytorium GitHub."
      )
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Zamknij") }
    }
  )
}
