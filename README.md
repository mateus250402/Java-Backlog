<h1 align="center">Games Backlog</h1>

<p align="center">
  <strong>Organize, avalie e descubra o próximo jogo que vale o seu tempo.</strong><br>
  App Android nativo, 100% local, com busca na IGDB, recomendações, sorteio e torneio.
</p>

<p align="center">
  <a href="https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk">
    <img src="https://img.shields.io/badge/Baixar%20APK-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Baixar APK">
  </a>
</p>

<p align="center">
  <a href="https://github.com/mateus250402/Java-Backlog/actions/workflows/android.yml"><img src="https://github.com/mateus250402/Java-Backlog/actions/workflows/android.yml/badge.svg" alt="Build Android"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Room-SQLite-003B57?logo=sqlite&logoColor=white" alt="Room">
  <img src="https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white" alt="minSdk 26">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.2">
</p>

<p align="center">
  <strong>Português</strong> · <a href="README.en.md">English</a>
</p>

<p align="center">
  <a href="#instalar">Instalar</a> ·
  <a href="#funcionalidades">Funcionalidades</a> ·
  <a href="#widgets">Widgets</a> ·
  <a href="#temas-goty">Temas GOTY</a> ·
  <a href="#como-funciona-a-nota">Nota</a> ·
  <a href="#chave-da-igdb">Chave da IGDB</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="#para-desenvolvedores">Desenvolvedores</a> ·
  <a href="#versão-pc-web">Versão PC</a>
</p>

---

## Telas

<p align="center">
  <img src="screenshots/android/backlog.jpg" alt="Backlog" width="250">
  <img src="screenshots/android/backlog-grade.jpg" alt="Grade do backlog" width="250">
  <img src="screenshots/android/detalhes.jpg" alt="Detalhes do jogo" width="250">
</p>
<p align="center">
  <img src="screenshots/android/nota-detalhada.jpg" alt="Nota detalhada" width="250">
  <img src="screenshots/android/adicionar.jpg" alt="Adicionar jogo" width="250">
  <img src="screenshots/android/para-voce.jpg" alt="Para você" width="250">
</p>
<p align="center">
  <img src="screenshots/android/torneio.jpg" alt="Torneio" width="250">
  <img src="screenshots/android/sorteio.jpg" alt="Sorteio" width="250">
  <img src="screenshots/android/estatisticas.jpg" alt="Estatísticas" width="250">
</p>

---

## Instalar

O app é distribuído como APK direto pelo GitHub (não está na Play Store).

1. No celular, baixe o **[games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk)**. O link sempre aponta para a versão mais recente.
2. Abra o arquivo. Se o Android pedir, permita **instalar apps desconhecidos** para o navegador ou o gerenciador de arquivos.
3. Abra o app, vá em **Ajustes** e cole o Client ID e o Client Secret da IGDB ([como conseguir](#chave-da-igdb)).

Para atualizar, não precisa voltar aqui: ao abrir, o app avisa quando há versão nova, baixa e abre o instalador do Android (confirme "Instalar"). Também dá para conferir em Ajustes > Atualizações. Seus jogos continuam lá.

<p align="center">
  <img src="screenshots/android/atualizacao.jpg" alt="Aviso de atualização disponível" width="250">
</p>

Requer Android 8.0 ou superior.

---

## Funcionalidades

| | |
|---|---|
| **Backlog** | Cards coloridos por plataforma (PlayStation, Xbox, Nintendo, PC e Retro, este com visual de fita cassete), com jogos ainda não jogados em tons de cinza. Busca enquanto digita, filtros e ordenação. |
| **Status** | Quero jogar, Jogando, Finalizado e Platinado, com data de término e horas jogadas. |
| **Nota simples ou detalhada** | Uma nota de 0 a 10, ou seis critérios com pesos e penalidade de desempenho. [Veja como funciona](#como-funciona-a-nota). |
| **Busca na IGDB** | Capa, gêneros, data de lançamento, nota da crítica, nota do público e sinopse. |
| **Para você** | Três abas: Em alta, Para você (baseada no seu gosto) e Aclamados. |
| **Sorteio** | Roleta que escolhe um jogo da fila quando você não consegue decidir. |
| **Torneio** | Chave mata-mata entre os jogos da fila. O vencedor é o próximo a jogar. |
| **Estatísticas** | Resumo, jogos por plataforma, distribuição das notas e gêneros favoritos. |
| **Temas** | Claro, escuro e 13 temas especiais inspirados nos vencedores de Jogo do Ano. |
| **Backup** | Exporte e restaure todo o backlog em um arquivo `.json`. |
| **Comparar com um amigo** | Abra o backup de outra pessoa e veja a afinidade, os jogos em comum e o que só cada um tem. |
| **Importar do PC** | Traga o `backlog.db` da versão desktop para o celular. |
| **Widgets** | Quatro widgets compactos para a tela inicial: Jogando agora, Sortear jogo, Quero jogar e Resumo. [Veja abaixo](#widgets). |
| **Consultar preço** | Nos jogos ainda não terminados, abre uma busca de preços no navegador. |

Tudo fica salvo no próprio celular. A única conexão externa é a API da IGDB, usada para buscar jogos e gerar recomendações.

---

## Widgets

| Widget | O que faz |
|--------|-----------|
| **Jogando agora** | Uma linha com o jogo que você está jogando. Aumente a altura para ver a capa. |
| **Sortear jogo** | Sorteia um jogo de "Quero jogar". Toque no resultado para abrir o jogo. |
| **Quero jogar** | Lista da fila com capa e plataforma. Toque em um jogo para abrir. |
| **Resumo** | Finalizados, fila, jogos do ano e horas jogadas. |

<p align="center">
  <img src="screenshots/android/widget-jogando.png" alt="Widget Jogando agora" width="400"><br>
  <img src="screenshots/android/widget-sortear.png" alt="Widget Sortear jogo" width="400"><br>
  <img src="screenshots/android/widget-resumo.png" alt="Widget Resumo" width="400"><br>
  <img src="screenshots/android/widget-quero-jogar.png" alt="Widget Quero jogar" width="400">
</p>

---

## Temas GOTY

Cada tema muda cores, fonte, ícones e adiciona efeitos aos cards. Além dos temas GOTY, há um tema para cada plataforma: PC, PlayStation, Xbox, Nintendo e Retro (apenas cores e estilo, sem logos).

<p align="center">
  <img src="screenshots/android/temas-especiais.jpg" alt="Escolha do tema especial" width="250">
  <img src="screenshots/android/goty-2026.jpg" alt="Backlog no tema GOTY 2026" width="250">
  <img src="screenshots/android/goty-2026-grade.jpg" alt="Grade no tema GOTY 2026" width="250">
</p>

| Ano | Inspirado em | Paleta |
|-----|--------------|--------|
| 2014 | Dragon Age: Inquisition | Fenda verde, carmim e ouro |
| 2015 | The Witcher 3 | Prata, sangue e medalhão |
| 2016 | Overwatch | Laranja heroico e céu claro |
| 2017 | Zelda: Breath of the Wild | Campos de Hyrule e azul Sheikah |
| 2018 | God of War | Gelo nórdico e vermelho espartano |
| 2019 | Sekiro | Tinta sumi-e, papel e vermelho |
| 2020 | The Last of Us Part II | Seattle tomada pelo verde |
| 2021 | It Takes Two | Livro infantil, rosa e azul |
| 2022 | Elden Ring | Ouro da Árvore Térrea |
| 2023 | Baldur's Gate 3 | Ouro, roxo illithid e vinho |
| 2024 | Astro Bot | Azul PlayStation e céu brilhante |
| 2025 | Clair Obscur: Expedition 33 | Marfim, pétalas e ouro |
| 2026 | GTA VI | Neon, pôr do sol e mar turquesa |

Os temas são homenagens de fã. Os nomes dos jogos pertencem aos seus donos.

---

## Como funciona a nota

**Simples:** uma nota de 0 a 10.

**Detalhada:** cada critério recebe de 0 a 10 e entra com um peso.

| Critério | Peso |
|----------|------|
| Jogabilidade | 25% |
| Diversão | 25% |
| História | 15% |
| Visual | 15% |
| Áudio | 10% |
| Conteúdo | 10% |

Um critério que não se aplica (por exemplo, História num jogo de corrida) pode ser marcado como N/A, e o peso dele é dividido entre os outros.

O desempenho não soma pontos, só desconta:

| Desempenho | Desconto |
|------------|----------|
| Sem prejuízos | 0 |
| Pequenos bugs ou quedas de fps | -0,5 |
| Problemas frequentes | -1,5 |
| Grave (crash, perda de save) | -3 |

A nota final é arredondada para o meio ponto mais próximo.

---

## Chave da IGDB

A IGDB é gratuita e usa uma conta da Twitch para liberar o acesso.

1. Entre em [dev.twitch.tv/console](https://dev.twitch.tv/console) com sua conta da Twitch. A Twitch exige autenticação em dois fatores ativada na conta.
2. Clique em **Register Your Application**.
3. Preencha:
   - **Name:** qualquer nome único, por exemplo `games-backlog-seunome`
   - **OAuth Redirect URLs:** `http://localhost`
   - **Category:** Application Integration
   - **Client Type:** Confidential
4. Salve, abra o app criado e copie o **Client ID**.
5. Clique em **New Secret** e copie o **Client Secret**.
6. No Games Backlog, vá em **Ajustes** e cole os dois valores.

Sem a chave, o backlog, as notas, o sorteio e o torneio continuam funcionando. Só a busca e as recomendações ficam desligadas.

---

## FAQ

**O Android bloqueou a instalação. E agora?**
Isso acontece com qualquer APK baixado fora da Play Store. Quando aparecer o aviso, toque em **Configurações** e ative **Permitir desta fonte** para o app que você usou para abrir o arquivo (navegador ou gerenciador de arquivos). Depois volte e instale.

**O Play Protect diz que o app é desconhecido.**
É porque o app não passou pela Play Store. Toque em **Mais detalhes** e depois em **Instalar mesmo assim**. O código está todo aqui no repositório.

**Vou perder meus jogos ao atualizar?**
Não. Instalar o APK novo por cima mantém os dados. Desinstalar o app, sim, apaga tudo, então faça um backup em `.json` antes.

**Meus dados vão para algum servidor?**
Não. Ficam só no celular. A IGDB recebe apenas os termos de busca.

**Já uso a versão PC. Dá para levar meus jogos?**
Sim. Copie o arquivo `backlog.db` (fica em `~/.games-backlog/` no Linux e macOS, ou `C:\Users\<você>\.games-backlog\` no Windows) para o celular e use **Ajustes > Importar do PC**.

**O app travou.**
Abra **Ajustes > Diagnóstico** para ver o registro do erro e mande junto ao abrir uma issue.

---

## Para desenvolvedores

### Stack do Android

| Camada | Tecnologia |
|--------|------------|
| Linguagem | Kotlin 2.2 |
| Interface | Jetpack Compose, Material 3 |
| Banco local | Room (SQLite) |
| Preferências | DataStore |
| Widget | Glance |
| Rede | Cliente HTTP próprio no módulo `core`, IGDB v4 via OAuth da Twitch |
| Build | Gradle (Kotlin DSL), R8 no release |
| CI | GitHub Actions |

### Estrutura

```
android/
├── core/   Lógica pura em Kotlin, sem dependência de Android: filtros, recomendação,
│           torneio, nota, consultas e parser da IGDB. Testada com JUnit.
└── app/    Room, DataStore, ViewModels, telas em Compose, temas e widget.
```

Separar a lógica em `core` permite testar tudo na JVM, sem emulador.

### Rodar localmente

```bash
git clone https://github.com/mateus250402/Java-Backlog.git
cd Java-Backlog/android
./gradlew :core:test            # testes da lógica
./gradlew :app:assembleRelease  # gera o APK em app/build/outputs/apk/release/
```

Ou abra a pasta `android/` no Android Studio e rode a configuração `app`.

### Como as recomendações funcionam

1. O app analisa os gêneros e temas dos jogos do seu backlog.
2. Cada gênero ou tema recebe um peso: `log2(quantidade + 1) × 3 + nota média × 1,2`.
3. A IGDB é consultada por jogos bem avaliados com esses gêneros e temas.
4. Saem da lista os jogos que você já tem, os que você ignorou, DLCs e coletâneas.
5. Os candidatos são pontuados pelo seu perfil e os melhores aparecem em **Para você**.

### Publicação

A cada push em `android/`, o workflow [`android.yml`](.github/workflows/android.yml) roda os testes, gera o APK de release e o publica:

| Branch | Release | Link |
|--------|---------|------|
| `main` | `android-latest` | [games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk) |
| outras | `android-preview` (prévia) | [games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-preview/games-backlog.apk) |

O APK é sempre assinado com a mesma chave, então cada versão instala por cima da anterior.

---

## Versão PC (web)

O projeto começou como uma aplicação web que roda no próprio computador e abre no navegador. Ela continua no repositório, na raiz.

<p align="center">
  <img src="screenshots/backlog.png" alt="Backlog no PC" width="400">
  <img src="screenshots/recommendation.png" alt="Recomendações no PC" width="400">
</p>

<details>
<summary>Mais telas da versão PC</summary>
<p align="center">
  <img src="screenshots/backlog2.png" alt="Backlog no PC" width="400">
  <img src="screenshots/add-game.png" alt="Adicionar jogo no PC" width="400">
  <img src="screenshots/tournament-select.png" alt="Seleção do torneio no PC" width="400">
  <img src="screenshots/tournament.png" alt="Torneio no PC" width="400">
</p>
</details>

**Stack:** Java 21, Spring Boot 3.2, Thymeleaf, HTMX 1.9, Bootstrap 5.3, SQLite (JdbcTemplate) e IGDB via WebClient.

**Rodar** (precisa do [JDK 21](https://adoptium.net/)):

```bash
git clone https://github.com/mateus250402/Java-Backlog.git
cd Java-Backlog
./gradlew bootRun
```

O navegador abre sozinho em `http://localhost:8080`. O banco é criado em `~/.games-backlog/backlog.db`, e a chave da IGDB é configurada em `/api-config`.

```
src/main/java/com/gamesbacklog/
├── controller/   Rotas MVC (backlog, jogos, recomendações, torneio, login)
├── service/      Regras de negócio, OAuth da Twitch e recomendação
├── repository/   SQL direto com JdbcTemplate
├── client/       IgdbClient (WebClient)
└── model/, dto/, util/
```

---

## Origem

O Games Backlog nasceu em [Haskell](https://github.com/mateus250402/games-backlog) (Scotty, Lucid e sqlite-simple), foi reescrito em Java com Spring Boot e depois ganhou o app Android nativo.

---

## Roadmap

Ideias para as próximas versões:

- [ ] Tema especial para cada novo Jogo do Ano
- [ ] App em inglês
- [ ] Sincronização opcional entre o celular e o PC

---

<p align="center">
  Feito por <a href="https://github.com/mateus250402">Mateus Cardoso Oliveira</a>
</p>
