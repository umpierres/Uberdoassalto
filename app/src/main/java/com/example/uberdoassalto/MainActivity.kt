package com.example.uberdoassalto

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.preference.PreferenceManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class Cidade(val nome: String, val lat: Double, val lon: Double)

class MainActivity : AppCompatActivity(), MapEventsReceiver {

    private lateinit var map: MapView
    private lateinit var txtValor: TextView
    private lateinit var txtInstrucao: TextView // Novo texto de alerta

    private var cidadeAtual = GeoPoint(-29.6880, -51.1322) // Novo Hamburgo padrão da sua lista
    private var ganhosTotais = 0.0

    private var modoSelecaoLocal = false

    private val meusServicos = mutableListOf<Marker>()

    private val handlerAutomatico = Handler(Looper.getMainLooper())
    private val runnableAtualizacao = object : Runnable {
        override fun run() {
            if (meusServicos.isNotEmpty()) {
                gerarAreasDeDemanda()
                Toast.makeText(applicationContext, "Mapa atualizado...", Toast.LENGTH_SHORT).show()
            }
            handlerAutomatico.postDelayed(this, 60000)
        }
    }

    private val listaCidades = listOf(
        Cidade("Novo Hamburgo", -29.6880, -51.1322),
        Cidade("Porto Alegre", -30.0346, -51.2177),
        Cidade("Canoas", -29.9189, -51.1771),
        Cidade("Caxias do Sul", -29.1685, -51.1794),
        Cidade("Pelotas", -31.7654, -52.3376),
        Cidade("Santa Maria", -29.6842, -53.8069),
        Cidade("São Leopoldo", -29.7547, -51.1491),
        Cidade("Rio Grande", -32.0353, -52.0986),
        Cidade("Passo Fundo", -28.2612, -52.4083),
        Cidade("Capão da Canoa", -29.7578, -50.0248),
        Cidade("Gramado", -29.3746, -50.8764)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().load(applicationContext, PreferenceManager.getDefaultSharedPreferences(applicationContext))

        val rootLayout = RelativeLayout(this)
        rootLayout.layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        )

        // mapa
        map = MapView(this)
        map.layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        )
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setMultiTouchControls(true)
        map.setBuiltInZoomControls(false)

        val mapEventsOverlay = MapEventsOverlay(this)
        map.overlays.add(0, mapEventsOverlay)

        rootLayout.addView(map)

        // --- NOVO: Texto de Instrução (Centralizado e Vermelho) ---
        txtInstrucao = TextView(this)
        txtInstrucao.text = "TOQUE NO MAPA PARA MARCAR O LOCAL"
        txtInstrucao.setTextColor(Color.WHITE)
        txtInstrucao.setBackgroundColor(Color.argb(220, 200, 0, 0)) // Vermelho forte
        txtInstrucao.setPadding(50, 30, 50, 30)
        txtInstrucao.textSize = 16f
        txtInstrucao.typeface = Typeface.DEFAULT_BOLD
        txtInstrucao.gravity = Gravity.CENTER

        val paramsInstrucao = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        paramsInstrucao.addRule(RelativeLayout.CENTER_IN_PARENT) // Bem no meio da tela
        txtInstrucao.layoutParams = paramsInstrucao
        txtInstrucao.visibility = View.GONE // Começa escondido

        rootLayout.addView(txtInstrucao)

        // ganhos
        val painelCentral = LinearLayout(this)
        val paramsPainel = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        paramsPainel.addRule(RelativeLayout.ALIGN_PARENT_TOP)
        paramsPainel.addRule(RelativeLayout.CENTER_HORIZONTAL)
        paramsPainel.topMargin = 120
        painelCentral.layoutParams = paramsPainel
        painelCentral.orientation = LinearLayout.VERTICAL
        painelCentral.gravity = Gravity.CENTER
        painelCentral.setBackgroundColor(Color.argb(230, 255, 255, 255))
        painelCentral.setPadding(50, 30, 50, 30)

        val minWidthPx = (250 * resources.displayMetrics.density).toInt()
        painelCentral.minimumWidth = minWidthPx

        val txtTitulo = TextView(this)
        txtTitulo.text = "Ganhos Hoje"
        txtTitulo.textSize = 14f
        txtTitulo.setTextColor(Color.DKGRAY)
        txtTitulo.gravity = Gravity.CENTER
        painelCentral.addView(txtTitulo)

        txtValor = TextView(this)
        atualizarTextoGanhos()
        txtValor.textSize = 28f
        txtValor.setTextColor(Color.parseColor("#00AA00"))
        txtValor.typeface = Typeface.DEFAULT_BOLD
        txtValor.gravity = Gravity.CENTER
        val paramsValor = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        paramsValor.setMargins(0, 0, 0, 20)
        txtValor.layoutParams = paramsValor
        painelCentral.addView(txtValor)

        // Spinner
        val spinnerCidades = Spinner(this)
        val paramsSpinner = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        spinnerCidades.layoutParams = paramsSpinner
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, listaCidades.map { it.nome })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCidades.adapter = adapter
        painelCentral.addView(spinnerCidades)

        rootLayout.addView(painelCentral)

        // zoom
        val painelZoom = LinearLayout(this)
        val paramsZoom = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        paramsZoom.addRule(RelativeLayout.ALIGN_PARENT_RIGHT)
        paramsZoom.addRule(RelativeLayout.CENTER_VERTICAL)
        paramsZoom.rightMargin = 30
        painelZoom.layoutParams = paramsZoom
        painelZoom.orientation = LinearLayout.VERTICAL

        val btnZoomIn = Button(this)
        btnZoomIn.text = "+"
        btnZoomIn.textSize = 20f
        btnZoomIn.typeface = Typeface.DEFAULT_BOLD
        btnZoomIn.setTextColor(Color.BLACK)
        btnZoomIn.setBackgroundColor(Color.LTGRAY)
        val paramsZBtn = LinearLayout.LayoutParams(120, 120)
        paramsZBtn.bottomMargin = 20
        btnZoomIn.layoutParams = paramsZBtn
        painelZoom.addView(btnZoomIn)

        val btnZoomOut = Button(this)
        btnZoomOut.text = "-"
        btnZoomOut.textSize = 20f
        btnZoomOut.typeface = Typeface.DEFAULT_BOLD
        btnZoomOut.setTextColor(Color.BLACK)
        btnZoomOut.setBackgroundColor(Color.LTGRAY)
        btnZoomOut.layoutParams = LinearLayout.LayoutParams(120, 120)
        painelZoom.addView(btnZoomOut)

        rootLayout.addView(painelZoom)

        // botoes baixo
        val barraBotoes = LinearLayout(this)
        val paramsBarra = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        paramsBarra.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        paramsBarra.bottomMargin = 60

        barraBotoes.layoutParams = paramsBarra
        barraBotoes.orientation = LinearLayout.HORIZONTAL
        barraBotoes.gravity = Gravity.CENTER
        barraBotoes.weightSum = 2f
        barraBotoes.setBackgroundColor(Color.argb(150, 255, 255, 255))
        barraBotoes.setPadding(0, 30, 0, 30)

        val btnCadastrar = Button(this)
        val paramsBtn2 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        paramsBtn2.setMargins(15, 0, 30, 0)
        btnCadastrar.layoutParams = paramsBtn2
        btnCadastrar.text = "REGISTRAR ROUBO"
        btnCadastrar.setBackgroundColor(Color.parseColor("#006400"))
        btnCadastrar.setTextColor(Color.WHITE)
        btnCadastrar.textSize = 12f
        barraBotoes.addView(btnCadastrar)

        rootLayout.addView(barraBotoes)
        setContentView(rootLayout)

        val mapController = map.controller
        mapController.setZoom(14.0)
        mapController.setCenter(cidadeAtual)

        btnZoomIn.setOnClickListener { mapController.zoomIn() }
        btnZoomOut.setOnClickListener { mapController.zoomOut() }

        spinnerCidades.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val cidadeSelecionada = listaCidades[position]
                cidadeAtual = GeoPoint(cidadeSelecionada.lat, cidadeSelecionada.lon)
                mapController.animateTo(cidadeAtual)
                mapController.setZoom(13.5)
                gerarAreasDeDemanda()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnCadastrar.setOnClickListener {
            modoSelecaoLocal = true
            txtInstrucao.visibility = View.VISIBLE
        }
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
        handlerAutomatico.post(runnableAtualizacao)
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
        handlerAutomatico.removeCallbacks(runnableAtualizacao)
    }

    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
        if (modoSelecaoLocal && p != null) {
            txtInstrucao.visibility = View.GONE

            abrirDialogoCadastro(p)
            modoSelecaoLocal = false
            return true
        }
        return false
    }

    override fun longPressHelper(p: GeoPoint?): Boolean {
        return false
    }

    private fun abrirDialogoCadastro(local: GeoPoint) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Novo Roubo")
        builder.setMessage("Local selecionado.")

        val layoutDialog = LinearLayout(this)
        layoutDialog.orientation = LinearLayout.VERTICAL
        layoutDialog.setPadding(50, 20, 50, 10)

        val inputValor = EditText(this)
        inputValor.hint = "Valor Estimado"
        inputValor.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        layoutDialog.addView(inputValor)

        val inputDesc = EditText(this)
        inputDesc.hint = "Descrição"
        inputDesc.inputType = InputType.TYPE_CLASS_TEXT
        layoutDialog.addView(inputDesc)

        builder.setView(layoutDialog)

        builder.setPositiveButton("Salvar") { dialog, _ ->
            val textoValor = inputValor.text.toString()
            val descricao = inputDesc.text.toString()

            if (textoValor.isNotEmpty()) {
                val valorDouble = textoValor.replace(",", ".").toDoubleOrNull() ?: 0.0

                ganhosTotais += valorDouble
                atualizarTextoGanhos()
                adicionarMarcadorServico(local, valorDouble, descricao)
                gerarAreasDeDemanda()

                Toast.makeText(this, "Registrado!", Toast.LENGTH_SHORT).show()
            }
        }
        builder.setNegativeButton("Cancelar") { dialog, _ ->
            dialog.cancel()
            // Se cancelar, esconde o aviso também, por garantia
            txtInstrucao.visibility = View.GONE
        }
        builder.show()
    }

    private fun atualizarTextoGanhos() {
        txtValor.text = String.format("R$ %.2f", ganhosTotais)
    }

    private fun adicionarMarcadorServico(ponto: GeoPoint, valor: Double, desc: String) {
        val marker = Marker(map)
        marker.position = ponto
        marker.title = "Serviço: R$ $valor"
        marker.snippet = desc
        meusServicos.add(marker)
    }

    // logica dos circulos e limites
    private fun gerarAreasDeDemanda() {
        map.overlays.clear()

        if (meusServicos.isEmpty()) {
            val mapEventsOverlay = MapEventsOverlay(this)
            map.overlays.add(mapEventsOverlay)
            map.invalidate()
            return
        }

        val pontosProcessados = mutableListOf<Boolean>()
        for (i in meusServicos.indices) pontosProcessados.add(false)

        // tamanho maximo do raio
        val distanciaAgrupamentoMetros = 600.0

        for (i in meusServicos.indices) {
            if (pontosProcessados[i]) continue

            val pinoMestre = meusServicos[i].position
            val clusterPoints = mutableListOf<GeoPoint>()
            clusterPoints.add(pinoMestre)

            pontosProcessados[i] = true

            var somaLat = pinoMestre.latitude
            var somaLon = pinoMestre.longitude

            // ve se tem outros roubos pertos
            for (j in i + 1 until meusServicos.size) {
                if (pontosProcessados[j]) continue

                val pinoVizinho = meusServicos[j].position
                val distancia = pinoMestre.distanceToAsDouble(pinoVizinho)

                if (distancia < distanciaAgrupamentoMetros) {
                    clusterPoints.add(pinoVizinho)
                    somaLat += pinoVizinho.latitude
                    somaLon += pinoVizinho.longitude
                    pontosProcessados[j] = true
                }
            }

            // centro do circulo
            val countVizinhos = clusterPoints.size
            val centroCluster = GeoPoint(somaLat / countVizinhos, somaLon / countVizinhos)


            var maxDistanciaDoCentro = 0.0
            for (p in clusterPoints) {
                val d = centroCluster.distanceToAsDouble(p)
                if (d > maxDistanciaDoCentro) maxDistanciaDoCentro = d
            }

            val raioCalculado = max(250.0, maxDistanciaDoCentro + 50.0)
            val raioCirculo = min(600.0, raioCalculado)

            val corCirculo: Int
            val textoDemanda: String
            val multiplicador: String

            if (countVizinhos == 1) {
                corCirculo = Color.argb(70, 255, 255, 0) // Amarelo
                textoDemanda = "Demanda Normal"
                multiplicador = String.format("%.1fx", Random.nextDouble(1.0, 1.3))
            } else if (countVizinhos in 2..4) {
                corCirculo = Color.argb(90, 255, 140, 0) // Laranja
                textoDemanda = "Alta Demanda"
                multiplicador = String.format("%.1fx", Random.nextDouble(1.4, 2.2))
            } else {
                corCirculo = Color.argb(100, 255, 0, 0) // Vermelho
                textoDemanda = "Dinâmico Explosivo"
                multiplicador = String.format("%.1fx", Random.nextDouble(2.5, 4.5))
            }
            //desenha o circulo
            val circulo = Polygon()
            circulo.points = Polygon.pointsAsCircle(centroCluster, raioCirculo)
            circulo.fillPaint.color = corCirculo
            circulo.outlinePaint.color = Color.TRANSPARENT
            circulo.title = textoDemanda
            map.overlays.add(circulo)

            val markerPreco = Marker(map)
            markerPreco.position = centroCluster
            markerPreco.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            markerPreco.title = "Dinâmico: $multiplicador"
            markerPreco.snippet = "$countVizinhos corridas na área"
            map.overlays.add(markerPreco)
        }

        val mapEventsOverlay = MapEventsOverlay(this)
        map.overlays.add(mapEventsOverlay)

        map.invalidate()
    }
}