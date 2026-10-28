# Usagi Music

Player de música Android (Kotlin + Jetpack Compose + Media3) com tema escuro minimalista.

## Recursos
- Biblioteca com as músicas locais do aparelho + busca, com abas: Músicas, Favoritas, Recentes, Playlists, Álbuns, Artistas e Pastas
- Ordenação por título, artista, álbum, mais recentes ou duração (a escolha fica salva)
- A biblioteca se atualiza sozinha quando entram ou saem músicas no aparelho
- Playlists salvas (criar, renomear, excluir, adicionar/remover músicas), favoritas e últimas 50 tocadas
- A fila e a posição da música são salvas: ao reabrir, o app volta pausado de onde parou
- Fila: tocar tudo, aleatório, repetir, "tocar a seguir", "adicionar à fila", remover/pular na fila
- Timer de sono (15/30/45/60 min ou fim da faixa) e velocidade de reprodução (0,75x a 2x)
- Capa do álbum também na notificação e na tela de bloqueio; sem capa, aparece o coelho do Usagi
- Reprodução em segundo plano com notificação e controles na tela de bloqueio (Media3 `MediaSessionService`)
- Equalizador (bandas e presets do sistema), Bass Boost e Volume extra (até +10 dB), tudo salvo
- Fade entre faixas (2, 4 ou 6 s): baixa o volume no fim de cada música e sobe no começo da próxima (não sobrepõe as duas músicas)
- Widget na tela inicial (4x2) com capa, título e controles
- Tela de abertura com o coelho e ícone temático (Android 13+)
- Visualizador de espectro em tempo real
- Capa do álbum (embutida no arquivo ou do MediaStore)
- Letras: importe um `.lrc` (sincronizado, com rolagem automática e toque para pular) ou `.txt`; ficam salvas no app
- Letras automáticas: escolha uma vez a pasta onde estão as músicas/.lrc (botão na tela de letra) e o app acha o `.lrc` com o mesmo nome do arquivo. Em Android 10 ou menor ele também lê o `.lrc` ao lado da música sem precisar escolher pasta

## Como compilar
1. Abra a pasta `UsagiMusic` no Android Studio (versão recente, JDK 17).
2. Aguarde o Gradle sincronizar (se sugerir atualizar o AGP/Gradle, pode aceitar).
3. Rode no celular (Run ▶) ou gere o APK em Build > Build APK(s).

## Permissões
- Música/áudio: ler a biblioteca do aparelho.
- Notificações: controles de mídia na barra.
- Microfone (`RECORD_AUDIO`): exigida pelo Android para o `Visualizer` ler o espectro. O app **não grava** nada.

## Estrutura
- `player/PlaybackService.kt` — ExoPlayer + MediaSession em serviço
- `player/AudioEffects.kt` — equalizador e visualizador
- `data/` — leitura do MediaStore e armazenamento de letras
- `ui/` — ViewModel, tema e telas (biblioteca, tocando agora, fila, equalizador)
