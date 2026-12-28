package app.wristbreeze

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlin.math.roundToInt

/**
 * Tons quentes sobre preto puro: na tela OLED o preto fica apagado. Nada de branco.
 * Cada cor vai do tom de quarto escuro ao de leitura durante o dia, conforme [brilho].
 */
private object Cor {
    var brilho by mutableFloatStateOf(0f)
    private fun tom(noite: Long, dia: Long) = lerp(Color(noite), Color(dia), brilho)
    val fundo = Color.Black
    val peca get() = tom(0xFF1B1712, 0xFF2A241C)
    val texto get() = tom(0xFFB8A78F, 0xFFF2E6D2)
    val fraco get() = tom(0xFF82755F, 0xFFC9B797)
    val destaque get() = tom(0xFFC08F50, 0xFFFFB45C)
    val ativo get() = tom(0xFF3D2B14, 0xFF5C3F1A)
    val alerta get() = tom(0xFFB8674F, 0xFFFF9478)
}

private val ALTURAS = listOf(
    9 to R.string.alt_topo, 10 to R.string.alt_alto, 11 to R.string.meio, 12 to R.string.alt_baixo, 13 to R.string.alt_fundo,
    1 to R.string.oscilar_tudo, 2 to R.string.oscilar_cima, 3 to R.string.oscilar_embaixo,
)
private val LADOS = listOf(
    9 to R.string.esquerda, 10 to R.string.meio_esquerda, 11 to R.string.meio, 12 to R.string.meio_direita, 13 to R.string.direita,
    1 to R.string.oscilar_tudo, 2 to R.string.oscilar_esquerda, 3 to R.string.oscilar_meio, 4 to R.string.oscilar_direita,
)

@Composable
private fun Mensagem.texto() = stringResource(id, *dados)

@Composable
fun AppDoAr(vm: ArViewModel, idioma: Idioma, mudarIdioma: (Idioma) -> Unit) {
    Cor.brilho = vm.brilho / 100f
    Box(Modifier.fillMaxSize().background(Cor.fundo)) {
        when (val tela = vm.tela) {
            Tela.Carregando -> Centro { Texto(stringResource(R.string.conectando), Cor.fraco) }
            Tela.Login -> TelaLogin(vm)
            is Tela.Escolha -> TelaEscolha(tela.aparelhos, vm)
            is Tela.Falha -> Centro {
                Texto(tela.mensagem.texto(), linhas = 6)
                Pilula(stringResource(R.string.tentar), Modifier.padding(top = 10.dp)) { vm.tentarDeNovo() }
                Pilula(stringResource(R.string.sair), Modifier.padding(top = 6.dp)) { vm.sair() }
            }
            is Tela.Controle -> Navegacao(vm, idioma, mudarIdioma)
        }
    }
}

@Composable
private fun Navegacao(vm: ArViewModel, idioma: Idioma, mudarIdioma: (Idioma) -> Unit) {
    val nav = rememberSwipeDismissableNavController()
    SwipeDismissableNavHost(nav, startDestination = "controle") {
        composable("controle") { ComAr(vm) { TelaControle(it, vm, nav::navigate) } }
        composable("altura") { ComAr(vm) { ListaVento(R.string.altura, ALTURAS, it.altura, vm.aviso, vm::mudarAltura) } }
        composable("lado") { ComAr(vm) { ListaVento(R.string.lado, LADOS, it.lado, vm.aviso, vm::mudarLado) } }
        composable("modo") {
            ComAr(vm) { ar ->
                Lista(R.string.modo, vm.aviso, Modo.entries.indexOf(ar.modo)) {
                    items(Modo.entries) {
                        Pilula(stringResource(it.nome), Modifier.fillMaxWidth(), it == ar.modo, icone = it.icone) { vm.mudarModo(it) }
                    }
                }
            }
        }
        composable("velocidade") {
            ComAr(vm) { ar ->
                Lista(R.string.velocidade, vm.aviso, ar.velocidades.indexOf(ar.velocidade)) {
                    items(ar.velocidades) {
                        Pilula(stringResource(it.nome), Modifier.fillMaxWidth(), it == ar.velocidade) { vm.mudarVelocidade(it) }
                    }
                }
            }
        }
        composable("mais") { ComAr(vm) { TelaMais(it, vm, idioma, nav::navigate) } }
        composable("idioma") {
            Lista(R.string.idioma, null, idioma.ordinal) {
                items(Idioma.entries) {
                    Pilula(stringResource(it.nome), Modifier.fillMaxWidth(), it == idioma) { mudarIdioma(it) }
                }
            }
        }
        composable("brilho") { TelaBrilho(vm.brilho, vm::mudarBrilho) }
    }
}

@Composable
private fun ComAr(vm: ArViewModel, conteudo: @Composable (Ar) -> Unit) {
    (vm.tela as? Tela.Controle)?.let { conteudo(it.ar) }
}

/** Encolhe tudo por igual nos relógios menores; o desenho foi feito para 225 dp de altura. */
@Composable
private fun NaMedida(conteudo: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Cor.fundo)) {
    val atual = LocalDensity.current
    val escala = (maxHeight / 225.dp).coerceAtMost(1f)
    CompositionLocalProvider(LocalDensity provides Density(atual.density * escala, atual.fontScale.coerceAtMost(1.1f)), conteudo)
}

@Composable
private fun TelaControle(ar: Ar, vm: ArViewModel, abrir: (String) -> Unit) = NaMedida {
    val foco = remember { FocusRequester() }
    var giro by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { foco.requestFocus() }
    Column(
        Modifier.fillMaxSize()
            .onRotaryScrollEvent {
                giro += it.verticalScrollPixels
                val passos = (giro / 100f).toInt()
                if (passos != 0) { giro -= passos * 100f; vm.mudarTemperatura(passos) }
                true
            }
            .focusRequester(foco).focusable(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val aviso = vm.aviso
        if (aviso != null) Box(Modifier.width(140.dp).height(32.dp), contentAlignment = Alignment.Center) {
            Texto(aviso.texto(), Cor.alerta, 12.sp, linhas = 2)
        } else {
            val modo = ar.modo
            val nome = stringResource(if (!ar.ligado) R.string.desligado else modo?.nome ?: R.string.ligado)
            Pilula(
                nome, Modifier.widthIn(min = 100.dp), altura = 32.dp, tamanho = 13.sp,
                icone = modo?.icone?.takeIf { ar.ligado }, habilitada = ar.ligado && ar.trocaModo,
            ) { abrir("modo") }
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Redondo("−", stringResource(R.string.diminuir), ar.ligado) { vm.mudarTemperatura(-1) }
            Column(Modifier.width(93.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Graus(ar.alvo, if (ar.ligado) Cor.destaque else Cor.ativo)
                ar.temperatura?.let {
                    val nome = ar.ambiente
                    val conhecido = if (nome == null) R.string.ambiente else comodoConhecido(nome)
                    val onde = if (conhecido != null) stringResource(conhecido) else nome.orEmpty()
                    Texto(
                        stringResource(R.string.ambiente_temp, if (onde.length > 11) onde.take(10) + "…" else onde, it),
                        Cor.fraco, 12.sp, Modifier.wrapContentWidth(unbounded = true),
                    )
                }
            }
            Redondo("+", stringResource(R.string.aumentar), ar.ligado) { vm.mudarTemperatura(1) }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ar.tem("verticalDirection")) Icone(R.drawable.ic_altura, stringResource(R.string.altura), ar.ligado) { abrir("altura") }
            Icone(R.drawable.ic_power, stringResource(if (ar.ligado) R.string.desligar else R.string.ligar), true, ar.ligado) { vm.ligarDesligar() }
            if (ar.tem("horizontalDirection")) Icone(R.drawable.ic_lado, stringResource(R.string.lado), ar.ligado) { abrir("lado") }
        }
        Box(
            Modifier.padding(top = 6.dp).size(64.dp, 32.dp).clip(CircleShape).background(Cor.peca)
                .clickable(role = Role.Button) { abrir("mais") },
            contentAlignment = Alignment.Center,
        ) { Desenho(R.drawable.ic_mais, stringResource(R.string.mais), 20.dp, Cor.texto) }
    }
}

/** O grau invisível à esquerda equilibra o da direita: assim os algarismos ficam no centro exato. */
@Composable
private fun Graus(valor: Int, cor: Color) = Row(Modifier.wrapContentWidth(unbounded = true)) {
    Texto("°", Color.Transparent, 34.sp, Modifier.clearAndSetSemantics { })
    Texto("$valor", cor, 48.sp, peso = FontWeight.Light)
    Texto("°", cor, 34.sp)
}

@Composable
private fun TelaMais(ar: Ar, vm: ArViewModel, idioma: Idioma, abrir: (String) -> Unit) {
    var confirmarSaida by remember { mutableStateOf(false) }
    Lista(R.string.mais, vm.aviso, 0) {
        if (ar.ligado) {
            if (ar.velocidades.isNotEmpty()) item {
                Pilula(stringResource(R.string.velocidade), Modifier.fillMaxWidth(), detalhe = ar.velocidade?.let { stringResource(it.nome) }) {
                    abrir("velocidade")
                }
            }
            items(ar.funcoes) {
                val ativa = ar.ativa(it)
                Pilula(
                    stringResource(it.nome), Modifier.fillMaxWidth(), ativa,
                    detalhe = stringResource(if (ativa) R.string.ligado else R.string.desligado),
                ) { vm.alternar(it) }
            }
        }
        item {
            Pilula(stringResource(R.string.brilho), Modifier.fillMaxWidth(), detalhe = stringResource(R.string.porcento, vm.brilho)) { abrir("brilho") }
        }
        item {
            Pilula(stringResource(R.string.idioma), Modifier.fillMaxWidth(), detalhe = stringResource(idioma.nome)) { abrir("idioma") }
        }
        item {
            Pilula(stringResource(if (confirmarSaida) R.string.sair_confirma else R.string.sair), Modifier.fillMaxWidth(), confirmarSaida) {
                if (confirmarSaida) vm.sair() else confirmarSaida = true
            }
        }
    }
}

@Composable
private fun TelaBrilho(valor: Int, mudar: (Int) -> Unit) = NaMedida {
    Column(
        Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val titulo = stringResource(R.string.brilho)
        Texto(titulo, Cor.fraco, 13.sp)
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Desenho(R.drawable.ic_brilho, null, 22.dp, Cor.destaque)
            Texto(stringResource(R.string.porcento, valor), Cor.destaque, 28.sp, Modifier.padding(start = 8.dp), FontWeight.Light)
        }
        val atualizado by rememberUpdatedState(mudar)
        val vista = LocalView.current
        BoxWithConstraints(
            Modifier.width(165.dp).height(44.dp)
                .semantics {
                    contentDescription = titulo
                    progressBarRangeInfo = ProgressBarRangeInfo(valor.toFloat(), 0f..100f)
                    setProgress { atualizado(it.roundToInt()); true }
                }
                .pointerInput(Unit) {
                    val margem = 13.dp.toPx()
                    fun ajustar(x: Float) = atualizado(((x - margem) / (size.width - 2 * margem) * 100).roundToInt())
                    awaitEachGesture {
                        // Consumir desde o toque impede que arrastar para a direita feche a tela
                        val toque = awaitFirstDown()
                        vista.parent?.requestDisallowInterceptTouchEvent(true)
                        toque.consume()
                        ajustar(toque.position.x)
                        drag(toque.id) { it.consume(); ajustar(it.position.x) }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val ate = 26.dp + (maxWidth - 26.dp) * (valor / 100f)
            Box(Modifier.fillMaxWidth().height(26.dp).clip(CircleShape).background(Cor.peca))
            Box(Modifier.width(ate).height(26.dp).clip(CircleShape).background(Cor.ativo), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.padding(end = 2.dp).size(22.dp).clip(CircleShape).background(Cor.destaque))
            }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(17.dp)) {
            Redondo("−", stringResource(R.string.menos_brilho), true) { mudar(valor - 10) }
            Redondo("+", stringResource(R.string.mais_brilho), true) { mudar(valor + 10) }
        }
    }
}

/** [marcado] é a posição do item ativo, que já aparece no centro ao abrir. */
@Composable
private fun Lista(@StringRes titulo: Int, aviso: Mensagem?, marcado: Int, itens: ScalingLazyListScope.() -> Unit) = ScalingLazyColumn(
    Modifier.fillMaxSize().background(Cor.fundo),
    state = rememberScalingLazyListState(initialCenterItemIndex = marcado.coerceAtLeast(0) + 1),
    contentPadding = PaddingValues(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    item { Texto(aviso?.texto() ?: stringResource(titulo), if (aviso != null) Cor.alerta else Cor.fraco, 13.sp, linhas = 2) }
    itens()
}

@Composable
private fun ListaVento(@StringRes titulo: Int, opcoes: List<Pair<Int, Int>>, atual: Int?, aviso: Mensagem?, escolher: (Int) -> Unit) =
    Lista(titulo, aviso, opcoes.indexOfFirst { it.first == atual }) {
        items(opcoes) { (valor, nome) ->
            Pilula(stringResource(nome), Modifier.fillMaxWidth(), ativa = valor == atual) { escolher(valor) }
        }
    }

@Composable
private fun TelaEscolha(aparelhos: List<Aparelho>, vm: ArViewModel) {
    ScalingLazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { Texto(vm.aviso?.texto() ?: stringResource(R.string.qual_ar), if (vm.aviso != null) Cor.alerta else Cor.fraco, 13.sp, linhas = 3) }
        items(aparelhos) { Pilula(it.nome ?: stringResource(R.string.ar_sem_nome), Modifier.fillMaxWidth()) { vm.escolher(it) } }
    }
}

@Composable
private fun TelaLogin(vm: ArViewModel) {
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var visivel by remember { mutableStateOf(false) }
    val pronto = email.isNotBlank() && senha.isNotEmpty() && !vm.ocupado
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Texto(vm.aviso?.texto() ?: stringResource(R.string.conta), if (vm.aviso != null) Cor.alerta else Cor.fraco, 13.sp, linhas = 5)
        Campo(stringResource(R.string.email), email, { email = it }, KeyboardType.Email, ImeAction.Next)
        Campo(stringResource(R.string.senha), senha, { senha = it }, KeyboardType.Password, ImeAction.Done, oculto = !visivel)
        Pilula(stringResource(if (visivel) R.string.ocultar_senha else R.string.mostrar_senha)) { visivel = !visivel }
        Pilula(stringResource(if (vm.ocupado) R.string.entrando else R.string.entrar), Modifier.fillMaxWidth(), ativa = pronto) {
            if (pronto) vm.entrar(email, senha)
        }
    }
}

@Composable
private fun Campo(
    nome: String, valor: String, mudar: (String) -> Unit, tipo: KeyboardType, acao: ImeAction, oculto: Boolean = false,
) {
    BasicTextField(
        valor, mudar,
        Modifier.fillMaxWidth().semantics { contentDescription = nome },
        singleLine = true,
        textStyle = TextStyle(color = Cor.texto, fontSize = 14.sp),
        cursorBrush = SolidColor(Cor.destaque),
        keyboardOptions = KeyboardOptions(keyboardType = tipo, imeAction = acao, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions.Default,
        visualTransformation = if (oculto) PasswordVisualTransformation() else VisualTransformation.None,
        decorationBox = { campo ->
            Box(
                Modifier.clip(RoundedCornerShape(20.dp)).background(Cor.peca).heightIn(min = 44.dp).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (valor.isEmpty()) Texto(nome, Cor.fraco)
                campo()
            }
        },
    )
}

// ---- peças ----

@Composable
private fun Centro(conteudo: @Composable () -> Unit) = Column(
    Modifier.fillMaxSize().padding(horizontal = 26.dp),
    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
) { conteudo() }

@Composable
private fun Texto(
    texto: String, cor: Color = Cor.texto, tamanho: TextUnit = 14.sp, modifier: Modifier = Modifier,
    peso: FontWeight = FontWeight.Normal, linhas: Int = 1,
) = Text(
    texto, modifier, color = cor, fontSize = tamanho, fontWeight = peso, textAlign = TextAlign.Center,
    maxLines = linhas, overflow = TextOverflow.Ellipsis, lineHeight = tamanho * 1.2f,
)

@Composable
private fun Pilula(
    texto: String, modifier: Modifier = Modifier, ativa: Boolean = false, @DrawableRes icone: Int? = null, detalhe: String? = null,
    altura: Dp = 44.dp, tamanho: TextUnit = 14.sp, habilitada: Boolean = true, acao: () -> Unit,
) = Row(
    modifier.clip(RoundedCornerShape(24.dp)).background(if (ativa) Cor.ativo else Cor.peca)
        .clickable(habilitada, role = Role.Button, onClick = acao).heightIn(min = altura).padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
) {
    val cor = if (ativa) Cor.destaque else Cor.texto
    if (icone != null) {
        Desenho(icone, null, (tamanho.value + 4).dp, if (altura < 44.dp) Cor.destaque else cor)
        Spacer(Modifier.width(6.dp))
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Texto(texto, cor, tamanho)
        if (detalhe != null) Texto(detalhe, if (ativa) Cor.destaque else Cor.fraco, 11.sp)
    }
}

@Composable
private fun Redondo(sinal: String, descricao: String, habilitado: Boolean, acao: () -> Unit) = Box(
    Modifier.size(52.dp).clip(CircleShape).background(Cor.peca)
        .clickable(habilitado, role = Role.Button, onClick = acao).semantics { contentDescription = descricao },
    contentAlignment = Alignment.Center,
) { Texto(sinal, if (habilitado) Cor.texto else Cor.ativo, 28.sp) }

@Composable
private fun Icone(@DrawableRes icone: Int, descricao: String, habilitado: Boolean, ativo: Boolean = false, acao: () -> Unit) = Box(
    Modifier.size(50.dp).clip(CircleShape).background(if (ativo) Cor.ativo else Cor.peca)
        .clickable(habilitado, role = Role.Button, onClick = acao),
    contentAlignment = Alignment.Center,
) {
    val cor = if (!habilitado) Cor.ativo else if (ativo) Cor.destaque else Cor.texto
    Desenho(icone, descricao, 24.dp, cor)
}

@Composable
private fun Desenho(@DrawableRes icone: Int, descricao: String?, tamanho: Dp, cor: Color) =
    Image(painterResource(icone), descricao, Modifier.size(tamanho), colorFilter = ColorFilter.tint(cor))
