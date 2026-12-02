# AuthLimbo

Plugin Paper (Minecraft 26.3, Java 25) do rejestracji i logowania w stylu LimboAuth.

- Pierwsze wejście: `/register <hasło> <powtórz hasło>`
- Kolejne wejścia: `/login <hasło>`
- Do czasu zalogowania gracz jest w "limbo": nie może się ruszać, pisać na czacie, używać komend (poza login/register), niszczyć/stawiać bloków, otwierać ekwipunku, dostawać obrażeń, jest oślepiony i niewidoczny dla innych.
- **Po zalogowaniu gracz jest dokładnie tam, gdzie się wylogował.**
  - Domyślnie (`limbo.teleport: false`) gracz stoi zamrożony w miejscu.
  - Opcjonalnie (`limbo.teleport: true`) jest przenoszony do punktu limbo, a jego pozycja zapisuje się na dysku (`limbo.yml`) - wraca na nią po zalogowaniu, nawet po crashu serwera.
- Hasła: PBKDF2-HMAC-SHA256 + sól, hashowanie poza głównym wątkiem.
- Komendy z hasłami są ukrywane w logach serwera.

## Komendy
| Komenda | Opis |
|---|---|
| `/register <hasło> <hasło>` (`/reg`) | rejestracja |
| `/login <hasło>` (`/l`) | logowanie |
| `/changepassword <stare> <nowe>` | zmiana hasła |
| `/authadmin unregister <nick>` | usunięcie konta (uprawnienie `authlimbo.admin`) |
| `/authadmin changepass <nick> <hasło>` | zmiana hasła gracza |
| `/authadmin reload` | przeładowanie configu |

## Jak zdobyć plik .jar
1. Wrzuć cały ten folder na GitHub (nowe repozytorium, gałąź `main`).
2. Wejdź w zakładkę **Actions** -> workflow **Build** -> ostatni przebieg.
3. Na dole w sekcji **Artifacts** pobierz `AuthLimbo` - w środku jest `AuthLimbo-1.0.0.jar`.
4. Wrzuć jar do `plugins/` na serwerze (Paper 26.3, Java 25).

Lokalnie: `gradle build` (Gradle 9+, JDK 25) -> `build/libs/AuthLimbo-1.0.0.jar`.

Jeśli build zgłasza, że nie znajduje `paper-api:26.3.build.+`, zmień wersję w `build.gradle.kts` na `26.2.build.+`
(i `api-version` w `plugin.yml`).
