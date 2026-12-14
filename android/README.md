# Games Backlog (Android)

App Android nativo e offline do Games Backlog, em Kotlin + Jetpack Compose.
Tudo fica no aparelho (Room/SQLite). A única conexão externa é a API IGDB (via Twitch), usada para busca de jogos e recomendações.

## Módulos

| Módulo | O que tem |
|--------|-----------|
| `core` | Lógica pura em Kotlin (sem Android): filtros, recomendação, sorteio, queries e parser da IGDB, cliente HTTP. Testada com JUnit. |
| `app`  | Android: Room, DataStore (chaves da API), ViewModels e telas Compose. |

## Rodar

1. Abra a pasta `android/` no Android Studio.
2. Rode a configuração `app` num emulador ou celular.
3. No app, toque em **⚙️ Ajustes** e informe o Client ID e o Client Secret da Twitch.

## Importar do PC

Em **⚙️ Ajustes → Backup → Importar do PC**, escolha o `backlog.db` da versão desktop (fica em `~/.games-backlog/backlog.db`, ou `C:\Users\<você>\.games-backlog\backlog.db` no Windows).
Se o banco tiver mais de uma conta, o app pergunta de qual importar. Jogos já existentes (mesmo título) são ignorados, e as recomendações ignoradas também vêm junto.

Linha de comando:

```bash
cd android
./gradlew :core:test          # testes da lógica
./gradlew :app:assembleDebug  # gera app/build/outputs/apk/debug/app-debug.apk
```

O GitHub Actions (`.github/workflows/android.yml`) roda os testes e publica o APK de debug como artefato em cada push.

## Telas

- **Backlog**: grade de cards com as cores por plataforma, busca, filtros e ordenação; toque para editar, excluir com "Desfazer".
- **Adicionar**: busca na IGDB, mostra o que já está no backlog, confirmação com plataforma, nota (0–10) e platina.
- **Para você**: recomendações por gêneros e temas, "Em Alta", ignorar com "Desfazer", link para review no YouTube.
- **O que jogar?**: sorteio por humor entre os jogos da fila.
