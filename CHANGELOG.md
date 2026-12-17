# Changelog

Novidades do app Android, da mais recente para a mais antiga. As versões novas entram aqui sozinhas a cada build da main, com o mesmo texto que aparece no aviso de atualização do app.

<!-- novas-versoes -->

## 1.3.540 (17/12/2026)
- Duelo de notas: sugestões menos duras e desfazer

## 1.3.535 (17/12/2026)
- Corrige build do Duelo de notas (import do ícone)

## 1.3.529 (17/12/2026)
- Corrigido o erro "is not a JsonObject" ao escolher a lista de troféus (ex.: Project Zomboid)
- "Escolher lista" agora mostra a lista da Steam primeiro quando o jogo existe lá (jogos de PC, ou PlayStation sem lista na PSN)

## 1.3.526 (17/12/2026)
- Troféus marcados à mão (ou ao mudar o status para Platinado) ganham a data real em que foram conquistados na PSN ou na Steam. A Retrospectiva e a Linha do tempo passam a mostrar a data certa das platinas antigas.
- A sincronização que já roda ao abrir o app agora também corrige a data de troféus já marcados quando a conta tem uma data mais antiga. Ela nunca muda uma data para mais tarde.

## 1.3.523 (17/12/2026)
- Tela do jogo: tempo de jogo (horas, data de término) e sessões agora ficam num grupo recolhível só
- Retrospectiva e Linha do tempo usam as datas reais dos troféus: antes, a data de término (que o app marca como "hoje" ao mudar o status ou importar) jogava quase tudo para 2026
- https://claude.ai/code/session019Jd187F4t34vD167ZCruAG

## 1.3.518 (17/12/2026)
- Tela do jogo mais limpa: só a nota fica aberta (sempre no modo direto); troféus, diário, campanha, sessões, sobre o jogo e status/plataforma/coleções viram grupos recolhíveis com resumo de uma linha
- Linha do tempo: todos os seus jogos ano a ano, com período, troféus, platina e fotos do diário (Estatísticas → Sua história)
- Retrospectiva do ano no estilo Wrapped: jogo do ano, platinas, troféu mais raro, mês mais ativo, maior nota
- Caçador de platina: platinas que faltam ordenadas por dificuldade (% de jogadores da PSN/Steam), tempo restante (100% do IGDB) ou progresso; busca as listas da fila de uma vez
- Guia de cada troféu: botão ? abre vídeo no YouTube ou guia escrito
- Trilha sonora no Spotify, detonado e guia de troféus no grupo "Trilha, guias e vídeos"
- Aviso de lançamento dos Aguardados agora com o botão Ver trailer
- Dicas do tutorial para tudo isso, mostradas também para quem já viu o tutorial antes

## 1.3.513 (17/12/2026)
- Excluir no detalhe mostra o próximo jogo

## 1.3.510 (17/12/2026)
- Trocar nomes em português da PSN pelo nome do IGDB

## 1.3.507 (16/12/2026)
- Juntar duplicados da importação e buscar capas que faltam

## 1.3.500 (16/12/2026)
- Jogos importados da PSN não entram mais com nomes como "Troféus do Battlefield 4". Os que já entraram assim são renomeados e ganham capa e dados da IGDB.

## 1.3.497 (16/12/2026)
- Fica na tela do jogo ao salvar

## 1.3.494 (16/12/2026)
- Importação: jogos com menos de 30% dos troféus entram como "Abandonado" (antes 15%). Os já importados como "Finalizado" abaixo de 30% passam para "Abandonado".

## 1.3.491 (16/12/2026)
- Novo status "Abandonado", para jogos que você testou ou largou. Conta como já jogado.
- Jogos importados da PSN e da Steam com troféu ou tempo de jogo entram como "Finalizado"; com menos de 15% dos troféus (ou menos de 2 h na Steam), como "Abandonado"; platinados como "Platinado".
- Os jogos que já tinham sido importados como "Quero jogar" e têm troféus ganhos são corrigidos sozinhos.

## 1.3.488 (16/12/2026)
- "Adicionar jogos das contas" agora separa a lista em grupos: jogados e novos (já marcados), parecidos com o que você tem (outra plataforma, remaster ou edição, mostrando "Você tem: ..."), sem sinal de que você jogou, e demos/programas.
- Cada jogo mostra a prova de que você jogou: troféus ganhos e % na PSN, horas na Steam (com a chave da API).

## 1.3.485 (16/12/2026)
- Steam: ao sincronizar, os jogos de PC do app que ainda não tinham lista ganham a lista da Steam, e as conquistas desbloqueadas são marcadas.
- Novo em Ajustes → APIs e contas: "Adicionar jogos das contas". Mostra os jogos da sua PSN e da Steam que ainda não estão no app; você escolhe quais adicionar e cada um vem da IGDB já com troféus e o que você ganhou online.
- Steam: chave da API opcional para ler a biblioteca toda (sem ela, entram os jogos recentes do perfil).

## 1.3.482 (16/12/2026)
- Cards alinhados com a nota

## 1.3.479 (16/12/2026)
- Mostrar "Onde parei" ao iniciar sessão

## 1.3.478 (16/12/2026)
- Troféus ganhos online são marcados sozinhos: os da PSN pela conta conectada e as conquistas da Steam pelo seu perfil público (Ajustes → APIs e contas → Steam). Nada que você marcou à mão é desmarcado.
- Na tela de troféus, o botão "Puxar troféus ganhos online" sincroniza na hora. A sincronização também roda ao abrir o app e em "Atualizar agora".

## 1.3.475 (16/12/2026)
- Nota dos cards estilo Metacritic

## 1.3.470 (16/12/2026)
- Tutorial: dica de como reordenar o Jogando agora (segure e arraste um card).

## 1.3.467 (16/12/2026)
- Jogando agora: quadrados, sem borda laranja e reordenar arrastando

## 1.3.466 (16/12/2026)
- Tutorial: cada tela mostra suas dicas na primeira vez que você abre (dá para pular).
- Ajustes → Tutorial e dicas: rever o tutorial do começo ou ler todas as dicas.

## 1.3.464 (16/12/2026)
- Em "Trocar lista", seus jogos da PSN são lidos na hora e aparecem primeiro, marcados como "você jogou".
- A busca automática prefere a versão que você jogou (ex.: PS4) em vez da de PS5 ou remaster de um amigo.
- Listas da Exophase (que não carregavam) não aparecem mais quando a PSN tem o jogo.

## 1.3.454 (16/12/2026)
- PSN: seus próprios jogos entram na busca mesmo quando a lista de amigos falha.
- Ajustes → APIs e contas mostra quantos jogos seus e de amigos o app leu da PSN, e o erro, se houver.

## 1.3.451 (16/12/2026)
- Detalhes: deslizar entre jogos da lista

## 1.3.450 (16/12/2026)
- Na tela de troféus, botões "Trocar lista" e "Remover lista" ficam visíveis logo abaixo do progresso.
- PSN: perfis extras para busca (Ajustes → APIs e contas). Adicione o ID da PSN de alguém com muitos jogos e troféus públicos para achar versões que nenhum amigo seu jogou, como a de PS4.

## 1.3.445 (16/12/2026)
- Troféus vêm primeiro da PSN; Steam e outras fontes só entram quando a PSN não tem o jogo (jogos de PC continuam pela Steam).
- Jogos que já tinham lista da Steam ou de outra fonte passam sozinhos para a lista da PSN, mantendo o que você marcou.
- Em "Escolher", os resultados da PSN aparecem primeiro.

## 1.3.442 (16/12/2026)
- Novo jeito de entrar na PSN: entre no site da PlayStation pelo navegador, abra a página do código e cole no app (Ajustes → APIs e contas).

## 1.3.439 (16/12/2026)
- O login da PSN agora abre em uma tela própria, com botão de recarregar e aviso quando a página da Sony não carrega.
- PSN fica em Ajustes → APIs e contas, junto da IGDB.

## 1.3.436 (16/12/2026)
- Entre na PSN em Ajustes → PlayStation Network, com o login da própria Sony
- Jogos de PlayStation passam a usar a lista oficial da PSN, com bronze, prata, ouro e platina
- Exclusivos como GTA VI são achados pelos jogos seus e dos seus amigos da PSN
- A marcação continua sua: funciona com o console offline

## 1.3.433 (16/12/2026)
- Troféus achados sozinhos: o app busca a lista assim que você abre o jogo, sem escolher versão
- Jogos de PC e jogos de PlayStation que também saíram na Steam usam a lista da Steam, em português, com a % de jogadores
- A platina é marcada sozinha quando você pega todos os outros troféus
- Ao parar o cronômetro, "Troféus e nota" abre o fim da sessão: marque o que pegou e onde parou, tudo opcional
- O card de Jogando agora mostra o progresso de troféus
- O Diário mostra os troféus no dia em que você pegou, junto com as fotos
- Estatísticas ganham um card de Troféus: total, deste mês, platinas e o mais raro

## 1.3.430 (16/12/2026)
- Corrigido o erro 403 ao buscar a lista de troféus

## 1.3.427 (16/12/2026)
- Ajustes: Acompanhar, sessões, nota, ordem dos cards e notícias sem filmes

## 1.3.424 (16/12/2026)
- Diário: guarde as fotos que você tira jogando, com data e legenda, numa linha do tempo por jogo
- Troféus: puxe a lista de troféus do jogo (PS4, PS5, Steam) e marque à mão os que pegou, mesmo jogando offline
- Ao marcar o último troféu, o jogo vira Platinado sozinho
- Onde parei: uma nota opcional por jogo, oferecida com um toque ao parar o cronômetro
- Notícias e trailers: só o que fala dos jogos e franquias da sua lista (botão de jornal em Meus jogos)

## 1.3.413 (16/12/2026)
- Recomendações agora têm só 3 abas: Para você, Aclamados e Em breve (saíram Em alta e Retro)
- "Em breve" não mostra mais os jogos que você já acompanha
- O número no card agora diz "seguindo no IGDB", que é de onde ele vem

## 1.3.410 (16/12/2026)
- Nova aba "Em breve" nas Recomendações: os jogos que ainda vão sair e que a galera mais aguarda
- "Acompanhar" coloca o jogo em Aguardados, com contagem regressiva e aviso no dia do lançamento

## 1.3.407 (15/12/2026)
- A franquia FIFA agora inclui os EA Sports FC

## 1.3.404 (15/12/2026)
- Os filtros de Coleção e Franquia mostram só os 5 primeiros, com um botão "Ver mais" para o resto

## 1.3.401 (15/12/2026)
- Franquias que se repetiam viram uma só (Mario e Mario Bros., Marvel e Spider-Man)
- O filtro de franquias mostra só as que têm 3 jogos ou mais, das maiores para as menores

## 1.3.398 (15/12/2026)
- "Backlog" agora se chama "Meus jogos"
- Novo filtro "Franquia": os jogos são agrupados sozinhos por série (God of War, Dark Souls...)
- Jogos com o mesmo nome (como God of War de 2005 e de 2018) agora são tratados como jogos diferentes em todo o app
- Restaurar backup não descarta mais um deles, e coleções e sessões voltam para o jogo certo
- Comparar com amigo, indicações e links de jogo abrem o God of War certo

## 1.3.391 (14/12/2026)
- Ao trocar de aba nas Recomendações, a lista volta para o topo.

## 1.3.388 (14/12/2026)
- Backlog agora fica no meio da barra de navegação

## 1.3.385 (14/12/2026)
- Cards de recomendação mais compactos, todos com a mesma altura e sem espaço vazio embaixo.
- Botão "Quero jogar" adiciona o jogo na hora, com a plataforma já escolhida (com Desfazer).
- Toque no card para escolher plataforma e status; segure para abrir a tela completa.

## 1.3.382 (14/12/2026)
- Tela inicial mais limpa: os jogos aparecem logo no topo
- Filtros num só botão ao lado da busca, com os ativos em chips que dá pra remover
- Ordenação em um ícone dentro da busca
- Estatísticas agora num ícone da barra de cima
- "Adicionar" virou botão flutuante no Backlog
- "O que jogar?" ficou só com humor + sorteio (torneio removido)
- Removidos: tradução do resumo, lembrete diário de sessões, atalhos do ícone, bloco das Configurações Rápidas, tela de jogos repetidos e os widgets Sortear, Quero jogar e Resumo
- "Importar do PC" agora fica dentro de Ajustes > Backup

## 1.3.379 (14/12/2026)
- Coleção junto dos outros filtros

## 1.3.376 (14/12/2026)
- Calendário: contagem à esquerda do ícone

## 1.3.375 (14/12/2026)
- Widget Jogando agora: só o botão play/stop

## 1.3.370 (14/12/2026)
- Widget Jogando agora: botões de sessão no layout de 1 linha

## 1.3.367 (14/12/2026)
- Calendário: contagem discreta ao lado do ícone

## 1.3.364 (14/12/2026)
- Sessões: cronômetro, painel rápido, play/stop no widget e registro da semana

## 1.3.363 (14/12/2026)
- Blocos de "Em números" com tamanho padronizado
- Média para zerar não se repete mais no topo dos detalhes
- Botões Review e Consultar preço ficam no topo, sem quebrar os cards
- Cards de jogos em andamento mostram um play com as horas que você já jogou
- https://claude.ai/code/session019Jd18BdcaCDvGdxsRbekfS

## 1.3.359 (14/12/2026)
- Calendário e widget com contagem do próximo lançamento

## 1.3.346 (14/12/2026)
- Tempo para zerar também ao adicionar um jogo (pesquisa e sugestões)
- Cards do backlog mostram um relógio ao lado das horas para zerar

## 1.3.343 (14/12/2026)
- CI: builds de main em fila para não publicar APK antigo

## 1.3.342 (14/12/2026)
- Sem barra de progresso nos jogos em andamento
- Tempo para zerar aparece em todos os jogos, junto do lançamento e das notas, em um card "Em números"
- https://claude.ai/code/session019Jd18BdcaCDvGdxsRbekfS

## 1.3.339 (14/12/2026)
- Dados dos jogos: rebusca no IGDB e limite do HowLongToBeat

## 1.3.330 (14/12/2026)
- Sua nota aparece resumida nos detalhes; toque para ver os critérios ou editar

## 1.3.331 (14/12/2026)
- Aguardados só pelo ícone de calendário

## 1.3.325 (14/12/2026)
- Tempo para zerar: atualização robusta + HowLongToBeat

## 1.3.324 (14/12/2026)
- Detalhes do jogo mudam conforme o status: o que você mais usa fica no topo
- Jogando: barra de progresso com quanto falta e sessões logo no início
- Finalizado: sua nota primeiro, depois o resumo da campanha
- Quero jogar: novo botão "Começar a jogar"
- Aguardado: lançamento no topo e botão de trailer
- Plataforma e status agora ficam no fim da tela

## 1.3.321 (14/12/2026)
- Aguardados: atalho fixo na barra do backlog

## 1.3.318 (14/12/2026)
- Coleções personalizadas

## 1.3.309 (14/12/2026)
- Comparar backlog com amigo por link ou QR + Indicados por amigos

## 1.3.302 (14/12/2026)
- Ajustes reorganizado em categorias: toque em uma para abrir só as opções dela.

## 1.3.297 (14/12/2026)
- O aviso de atualização agora mostra o que muda na versão nova
- Depois de atualizar, o app mostra uma vez as novidades da versão
- Histórico de novidades no GitHub (CHANGELOG.md e página da release)

## 14/12/2026 (antes do changelog automático)
- Sessões de jogo: "joguei hoje", calendário de atividade e soma de horas
- "O que jogar?" com sorteio por humor (curto, relaxante, história, desafio...)
- Backup automático em uma pasta ou no Google Drive
- Compartilhar jogos com amigos por link, com a capa do jogo
- Descrição do jogo em inglês com botão Traduzir, e versão certa do jogo no IGDB
- Recomendações mais variadas e explicadas, aba Retro e carregamento mais rápido
- Plataforma Retro com card de fita cassete e temas de plataforma
- Review no YouTube nos detalhes de jogos ainda não adicionados

## 13/12/2026
- Atualizador automático dentro do app
- Widgets compactos e "Ver jogo" no sorteio
- Sorteio e duelo sem os jogos que você já está jogando
- Build otimizado e capas mais leves
- Jogando agora, data e horas para finalizar, estatísticas, torneio, comparação com amigo, backup em .json e widget
- Importar do PC, visual Material 3, tema escuro e nota detalhada
- Primeira versão do app Android
