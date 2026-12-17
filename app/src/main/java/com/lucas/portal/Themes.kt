package com.lucas.portal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

enum class PanelStyle { PIXEL, NEON, COSMIC }

data class LauncherTheme(
    val id: String,
    val name: String,
    val description: String,
    val style: PanelStyle,
    val bgTop: Color,
    val bgBottom: Color,
    val panel: Color,
    val panelDark: Color,
    val border: Color,
    val accent: Color,
    val accent2: Color,
    val text: Color,
    val textDim: Color,
    val font: FontFamily,
    val weight: FontWeight,
    val letterSpacing: TextUnit,
    val nickname: String,
    val tasksTitle: String,
    val curiosityTitle: String,
    val drawerTitle: String,
    val progressLabel: String,
    val emptyTasks: String,
    val curiosities: List<String>,
)

object Themes {

    val pixel = LauncherTheme(
        id = "pixel",
        name = "Pixel RPG",
        description = "Janelas de RPG clássico, vila à noite e ícones em pixel art",
        style = PanelStyle.PIXEL,
        bgTop = Color(0xFF1B1036),
        bgBottom = Color(0xFF120B24),
        panel = Color(0xFF2B3A8F),
        panelDark = Color(0xFF141C4F),
        border = Color(0xFFF3EBD3),
        accent = Color(0xFFF2C14E),
        accent2 = Color(0xFF5FC25A),
        text = Color(0xFFF3EBD3),
        textDim = Color(0xFFB9B3D6),
        font = FontFamily.Monospace,
        weight = FontWeight.Bold,
        letterSpacing = 0.sp,
        nickname = "aventureiro",
        tasksTitle = "MISSÕES DO DIA",
        curiosityTitle = "PERGAMINHO DO DIA",
        drawerTitle = "INVENTÁRIO",
        progressLabel = "XP",
        emptyTasks = "Nenhuma missão ainda. Toque em + para criar uma.",
        curiosities = listOf(
            "Os ferreiros eram tão importantes nas vilas medievais que \"Smith\" (ferreiro) virou um dos sobrenomes mais comuns do inglês.",
            "Muitas vilas medievais giravam em torno de uma feira semanal, onde se trocavam grãos, lã, ferramentas e animais.",
            "Os pergaminhos medievais eram feitos de pele de animal, geralmente de bezerro, ovelha ou cabra.",
            "Uma armadura completa de placas pesava em geral entre 15 e 25 kg, distribuídos pelo corpo todo.",
            "Os primeiros relógios mecânicos de torre apareceram na Europa no fim do século XIII.",
            "Os moinhos de vento se espalharam pela Europa a partir do século XII para moer grãos.",
            "O xadrez chegou à Europa medieval vindo do mundo árabe, por volta do ano 1000.",
            "Dica de aventureiro: missões pequenas concluídas valem mais XP do que uma missão enorme parada.",
            "Dica de aventureiro: antes de sair da vila, confira o inventário. Antes de abrir um app, confira as missões.",
            "Dica de aventureiro: descansar também recupera HP. Pausa não é derrota.",
        ),
    )

    val neon = LauncherTheme(
        id = "neon",
        name = "Rock Neon",
        description = "Preto, roxo e rosa neon com luzes de palco",
        style = PanelStyle.NEON,
        bgTop = Color(0xFF0B0612),
        bgBottom = Color(0xFF050308),
        panel = Color(0xCC120A1C),
        panelDark = Color(0xEE07040C),
        border = Color(0xFFFF2E93),
        accent = Color(0xFFFF2E93),
        accent2 = Color(0xFFB026FF),
        text = Color(0xFFFBEFFF),
        textDim = Color(0xFFB79CC8),
        font = FontFamily.SansSerif,
        weight = FontWeight.Black,
        letterSpacing = 0.5.sp,
        nickname = "rockstar",
        tasksTitle = "SETLIST DO DIA",
        curiosityTitle = "CURIOSIDADE DO ROCK",
        drawerTitle = "BACKSTAGE",
        progressLabel = "PLAY",
        emptyTasks = "Setlist vazia. Toque em + para adicionar uma faixa.",
        curiosities = listOf(
            "O nome Led Zeppelin veio de uma piada: diziam que a banda ia afundar \"como um balão de chumbo\".",
            "\"Smoke on the Water\", do Deep Purple, conta o incêndio do cassino de Montreux durante um show de Frank Zappa, em 1971.",
            "Rick Allen, baterista do Def Leppard, seguiu na banda depois de perder um braço em 1984, usando uma bateria adaptada.",
            "Em 2013 o Metallica tocou na Antártida e virou a primeira banda a se apresentar nos sete continentes no mesmo ano.",
            "Dave Grohl era o baterista do Nirvana e, ao fundar o Foo Fighters, gravou quase todos os instrumentos do primeiro disco sozinho.",
            "O nome AC/DC foi tirado de uma inscrição numa máquina de costura da irmã dos irmãos Young.",
            "Pete Best foi o baterista dos Beatles até 1962, quando Ringo Starr assumiu as baquetas.",
            "Neil Peart, o baterista do Rush, também escrevia a maior parte das letras da banda.",
            "\"The Dark Side of the Moon\", do Pink Floyd, passou mais de 900 semanas na parada de álbuns da Billboard.",
            "\"Bohemian Rhapsody\", do Queen, foi gravada em 1975 com dezenas de camadas de vozes sobrepostas.",
        ),
    )

    val cosmic = LauncherTheme(
        id = "cosmic",
        name = "Cosmic Explorer",
        description = "Azul espacial, ciano e dourado, com estrelas e planetas",
        style = PanelStyle.COSMIC,
        bgTop = Color(0xFF050A24),
        bgBottom = Color(0xFF16306B),
        panel = Color(0xCC0D1840),
        panelDark = Color(0xEE070D2A),
        border = Color(0xFFE8B84A),
        accent = Color(0xFF3FD0E0),
        accent2 = Color(0xFFE8B84A),
        text = Color(0xFFEAF4FF),
        textDim = Color(0xFF9DB3D9),
        font = FontFamily.SansSerif,
        weight = FontWeight.Light,
        letterSpacing = 1.5.sp,
        nickname = "explorador",
        tasksTitle = "PLANO DE VOO",
        curiosityTitle = "DIÁRIO DE BORDO",
        drawerTitle = "HANGAR",
        progressLabel = "ÓRBITA",
        emptyTasks = "Plano de voo vazio. Toque em + para traçar uma rota.",
        curiosities = listOf(
            "Um dia em Vênus dura mais do que um ano em Vênus: o planeta gira devagar e dá a volta no Sol mais rápido.",
            "A luz do Sol leva cerca de 8 minutos para chegar até a Terra.",
            "Saturno é tão pouco denso que, em teoria, boiaria numa banheira gigante cheia de água.",
            "A Grande Mancha Vermelha de Júpiter é uma tempestade maior do que a Terra inteira.",
            "Sem vento na Lua, as pegadas dos astronautas podem durar milhões de anos.",
            "O Monte Olimpo, em Marte, tem quase três vezes a altura do Everest.",
            "Uma colher de chá de material de estrela de nêutrons pesaria bilhões de toneladas.",
            "A Voyager 1, lançada em 1977, é o objeto feito por humanos mais distante da Terra.",
            "A Estação Espacial Internacional dá uma volta completa na Terra a cada 90 minutos, mais ou menos.",
            "Segundo estimativas, há mais estrelas no universo observável do que grãos de areia em todas as praias da Terra.",
        ),
    )

    val all = listOf(pixel, neon, cosmic)

    fun byId(id: String): LauncherTheme = all.firstOrNull { it.id == id } ?: pixel
}
