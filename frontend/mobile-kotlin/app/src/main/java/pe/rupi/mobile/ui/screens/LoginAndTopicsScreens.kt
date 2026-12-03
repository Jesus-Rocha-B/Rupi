package pe.rupi.mobile.ui.screens

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import pe.rupi.mobile.BuildConfig
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.remote.RupiServerConfig
import pe.rupi.mobile.ui.components.ScreenScaffold
import pe.rupi.mobile.ui.state.RouteDetailUiState
import pe.rupi.mobile.ui.state.TopicsUiState

private fun isEmulator(): Boolean {
	val fp = Build.FINGERPRINT.lowercase()
	val model = Build.MODEL.lowercase()
	val hw = Build.HARDWARE.lowercase()
	val prod = Build.PRODUCT.lowercase()
	return fp.startsWith("generic") || fp.startsWith("unknown") ||
		model.contains("google_sdk") || model.contains("emulator") ||
		model.contains("android sdk") || hw.contains("goldfish") ||
		hw.contains("ranchu") || prod.contains("sdk") || prod.contains("google_sdk")
}

private var heroGreetingView: TextView? = null

/** Actualiza los saludos ya dibujados cuando llega el nombre real del estudiante. */
internal fun refreshStudentGreetings() {
	heroGreetingView?.text = "¡Aprende jugando${StudentIdentity.greetingSuffix()}!"
	refreshTutorGreeting()
}

/**
 * Pantalla de bienvenida, inicio de sesión y registro escolar inspirada fielmente en Duolingo:
 * mascota Rupi centrada, campos con iconos a la izquierda (usuario, correo, candado) y botones limpios sin iconos.
 */
fun mountLoginScreen(
	scaffold: ScreenScaffold,
	onLogin: (serverUrl: String, username: String, password: String) -> Unit,
	onRegister: (String, String, String, String, String, String, (String) -> Unit) -> Unit,
	onOpenSavedSummaries: () -> Unit,
	onDemoSlotReady: (slot: LinearLayout, serverUrl: String) -> Unit = { _, _ -> }
) {
	scaffold.mountLoginPage()

	// Servidor configurado al compilar (rupiServerUrl); vacío si falta y la app lo avisa al ingresar.
	val defaultServer = RupiServerConfig.resolve(BuildConfig.RUPI_SERVER_URL, BuildConfig.DEBUG, isEmulator()).orEmpty()

	fun renderAuthForm(isRegister: Boolean, loginAlias: String = "") {
		scaffold.rebuildBody(preserveScroll = false) {
			val context = scaffold.currentContainer().context
			val dp = { n: Int -> scaffold.dp(n) }

			val illustration = ImageView(context).apply {
				setImageResource(R.drawable.login_welcome)
				contentDescription = "Rupi"
				adjustViewBounds = true
				scaleType = ImageView.ScaleType.FIT_CENTER
				maxHeight = dp(context.resources.configuration.screenHeightDp * 41 / 100)
			}
			val welcome = LinearLayout(context).apply {
				orientation = LinearLayout.VERTICAL
				addView(illustration, LinearLayout.LayoutParams(-1, -2))
				addView(label(context, "¡Únete a la aventura!", 28f, RupiUi.FOREST, title = true).apply {
					gravity = Gravity.CENTER
				}, LinearLayout.LayoutParams(-1, -2))
			}
			addView(welcome, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
			val entrance = ObjectAnimator.ofFloat(welcome, View.TRANSLATION_Y, dp(8).toFloat(), 0f).apply {
				duration = 380
				interpolator = AccelerateDecelerateInterpolator()
			}
			welcome.cancelOnDetach(entrance)
			entrance.start()
			card {
				addView(label(context, if (isRegister) "Crea tu cuenta" else "Inicia sesión", 25f, RupiUi.FOREST, title = true).apply {
					gravity = Gravity.CENTER
					setPadding(0, 0, 0, dp(6))
				})
				if (isRegister) {
                    val nameInput = input(label = "", hintText = "Nombres", iconRes = R.drawable.ic_user)
                    val emailInput = input(label = "", hintText = "Correo electrónico", iconRes = R.drawable.ic_mail)
                    val aliasInput = input(label = "", hintText = "Alias", iconRes = R.drawable.ic_user)
                    val passwordInput = input(label = "", password = true, hintText = "Contraseña", iconRes = R.drawable.ic_lock)
                    val repeatInput = input(label = "", password = true, hintText = "Repite tu contraseña", iconRes = R.drawable.ic_lock)
                    button("Crear cuenta", kind = RupiUi.Kind.LOGIN_ORANGE) {
                        val name = nameInput.text.toString().trim()
                        val email = emailInput.text.toString().trim()
                        val alias = aliasInput.text.toString().trim()
                        val password = passwordInput.text.toString()
                        val confirmation = repeatInput.text.toString()
                        when {
                            name.isEmpty() || email.isEmpty() || alias.isEmpty() || password.isEmpty() ->
                                scaffold.showLocalNotice("Completa los cinco campos para crear tu cuenta.")
                            password != confirmation -> scaffold.showLocalNotice("Las contraseñas deben coincidir.")
                            else -> onRegister(defaultServer, name, email, alias, password, confirmation) { username ->
                                renderAuthForm(false, username)
                            }
                        }
                    }
				} else {
					// LOGIN / INICIO DE SESIÓN (Fiel a la imagen 2 de Duolingo)
					// Los campos llevan icono a la izquierda; el botón no lleva icono.
					val userInput = input(label = "", hintText = "Correo o usuario", iconRes = R.drawable.ic_user).apply { setText(loginAlias) }
					val passwordInput = input(label = "", password = true, hintText = "Contraseña", iconRes = R.drawable.ic_lock)
					listOf(userInput, passwordInput).forEach { field ->
						field.background = android.graphics.drawable.StateListDrawable().apply {
							addState(intArrayOf(android.R.attr.state_focused), RupiUi.rounded(Color.WHITE, dp(14).toFloat(), dp(2), RupiUi.Kind.LOGIN_ORANGE.face))
							addState(intArrayOf(), RupiUi.rounded(Color.WHITE, dp(14).toFloat(), dp(2), RupiUi.SOFT_LINE))
						}
					}
					val form = currentContainer()
					val passwordRow = FrameLayout(context)
					val fieldParams = passwordInput.layoutParams
					form.removeView(passwordInput)
					passwordInput.setPaddingRelative(dp(16), dp(12), dp(52), dp(12))
					passwordRow.addView(passwordInput, FrameLayout.LayoutParams(-1, -2))
					passwordRow.addView(ImageButton(context).apply {
						setImageResource(R.drawable.login_eye)
						background = RupiUi.rounded(Color.TRANSPARENT, dp(12).toFloat())
						contentDescription = "Mostrar contraseña"
						setOnClickListener {
							val reveal = passwordInput.transformationMethod != null
							val cursor = passwordInput.selectionEnd
							passwordInput.transformationMethod = if (reveal) null else android.text.method.PasswordTransformationMethod.getInstance()
							passwordInput.setSelection(cursor.coerceIn(0, passwordInput.length()))
							contentDescription = if (reveal) "Ocultar contraseña" else "Mostrar contraseña"
						}
					}, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
					form.addView(passwordRow, fieldParams)


					// Enlace ¿Olvidaste tu contraseña? alineado a la derecha
					val forgotLayout = LinearLayout(context).apply {
						orientation = LinearLayout.HORIZONTAL
						gravity = Gravity.END or Gravity.CENTER_VERTICAL
						minimumHeight = dp(32)
						isClickable = true
						isFocusable = true
						setPadding(0, dp(2), 0, dp(4))
						setOnClickListener {
							scaffold.showLocalNotice("Pídele a tu profesor o profesora que restablezca tu clave escolar.")
						}
					}
					forgotLayout.addView(TextView(context).apply {
						text = "¿Olvidaste tu contraseña?"
						typeface = RupiUi.fontBold(context)
						textSize = 13f
						setTextColor(RupiUi.MUTED)
						setSingleLine(true)
					})
					addView(forgotLayout, LinearLayout.LayoutParams(-1, -2))

					// Botón de Ingreso limpio (sin iconos en el botón)
					button("Ingresar", kind = RupiUi.Kind.TANGERINE) {
						val username = userInput.text.toString().trim()
						val secret = passwordInput.text.toString()
						if (username.isBlank() || secret.isBlank()) {
							scaffold.showLocalNotice("Escribe tu correo o usuario y tu contraseña para ingresar.")
						} else {
							passwordInput.setText("")
							onLogin(defaultServer, username, secret)
						}
					}
				}

				// Acción táctil para cambiar entre el acceso y el formulario de registro.
				val toggleRow = LinearLayout(context).apply {
					orientation = LinearLayout.HORIZONTAL
					gravity = Gravity.CENTER
					minimumHeight = dp(48)
					setPadding(0, dp(8), 0, dp(4))
				}
				toggleRow.addView(TextView(context).apply {
					text = if (isRegister) "¿Ya tienes una cuenta? " else "¿No tienes una cuenta? "
					typeface = RupiUi.fontBody(context)
					textSize = 13.5f
					setTextColor(RupiUi.MUTED)
					setSingleLine(true)
				})
				val toggleButton = Button(context).apply {
					text = if (isRegister) "Inicia sesión" else "Regístrate"
					isAllCaps = false
					minHeight = dp(48)
					minWidth = dp(48)
					textSize = 13.5f
					typeface = RupiUi.fontExtraBold(context)
					stateListAnimator = null
					background = RupiUi.tactile(context, RupiUi.Kind.STICKER, radiusDp = 12)
					setTextColor(RupiUi.tactileText(RupiUi.Kind.STICKER))
					setPadding(dp(10), dp(6), dp(10), dp(10))
					contentDescription = if (isRegister) "Volver al inicio de sesión" else "Abrir registro escolar"
					setOnClickListener { if (!scaffold.isBusy) renderAuthForm(isRegister = !isRegister) }
				}
				toggleRow.addView(toggleButton, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
				addView(toggleRow, LinearLayout.LayoutParams(-1, -2))
			}

			// Acceso técnico de prueba local: solo si el servidor lo ofrece y en compilación de desarrollo, como la web.
			if (!isRegister && BuildConfig.DEBUG) {
				val demoSlot = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
				addView(demoSlot, LinearLayout.LayoutParams(-1, -2))
				onDemoSlotReady(demoSlot, defaultServer)
			}

			// Botón de resúmenes sin conexión
			button("Estudiar sin conexión\nResúmenes descargados", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_download) {
				onOpenSavedSummaries()
			}
			// El formulario conserva sus márgenes de lectura junto a la ilustración panorámica.
			val body = currentContainer()
			for (index in 0 until body.childCount) {
				val child = body.getChildAt(index)
				if (child === welcome) continue
				val params = child.layoutParams as LinearLayout.LayoutParams
				params.marginStart = dp(12)
				params.marginEnd = dp(12)
				child.layoutParams = params
			}
		}
	}

	renderAuthForm(isRegister = false)
}

private var selectedRouteFilter: Int = 0 // 0: Rutas RUPI Escuela, 1: Rutas Comunidad
private var lastTopicsStateCache: TopicsUiState? = null
private var lastOnOpenRouteCache: ((LearningRouteSummary) -> Unit)? = null

/**
 * Pantalla principal con Top Stats Bar y Fixed Bottom Navbar estilo Duolingo:
 * Camino (Rutas) | Tutor IA (Chat) | Misiones (Retos) | Logros (Aula) | Perfil
 */
fun mountTopicsScreen(
	scaffold: ScreenScaffold,
	onOpenDailyChallenge: () -> Unit,
	onOpenDailyGoal: () -> Unit,
	onOpenAchievements: () -> Unit,
	onJoinByCode: (String) -> Unit,
	onOpenNotifications: () -> Unit,
	onOpenSavedSummaries: () -> Unit,
	onOpenCompleted: () -> Unit,
	onOpenRoadmaps: (community: Boolean) -> Unit = {},
	onEventCardReady: (android.view.View) -> Unit = {},
	onLogout: () -> Unit,
	onProfileReady: (LinearLayout) -> Unit = {},
	onProfileSelected: () -> Unit = {},
	initialTab: Int = 0,
	onTabChanged: (Int) -> Unit = {},
	onNoticesReady: (LinearLayout) -> Unit = {},
	onBadgesReady: (LinearLayout) -> Unit = {},
	onQuestsReady: (LinearLayout) -> Unit = {},
	onQuestsSelected: () -> Unit = {},
	routesProvider: () -> List<LearningRouteSummary> = { emptyList() },
	onAskTutor: (String?, String, List<Pair<String, String>>, (String) -> Unit, (String) -> Unit) -> Unit =
		{ _, _, _, _, onError -> onError("Rupi no puede responder ahora. Inténtalo de nuevo en un momento.") },
	tutorConsentActions: TutorConsentActions? = null,
	onLoadTutorSupport: (String, (pe.rupi.mobile.data.model.TutorSupport) -> Unit) -> Unit = { _, _ -> },
	onOpenReviewLibrary: (() -> Unit)? = null
): LinearLayout {
	lateinit var routesContainer: LinearLayout

	// Contenedores para cada pestana
	lateinit var routesSection: LinearLayout
	lateinit var tutorSection: LinearLayout
	lateinit var questsSection: LinearLayout
	lateinit var questsLogoJump: android.animation.ObjectAnimator
	lateinit var achievementsSection: LinearLayout
	lateinit var profileSection: LinearLayout

	fun applyTab(index: Int) {
		routesSection.visibility = if (index == 0) View.VISIBLE else View.GONE
		tutorSection.visibility = if (index == 1) View.VISIBLE else View.GONE
		val enteringQuests = index == 2 && questsSection.visibility != View.VISIBLE
		questsSection.visibility = if (index == 2) View.VISIBLE else View.GONE
		if (enteringQuests && android.animation.ValueAnimator.areAnimatorsEnabled()) questsLogoJump.start()
		if (index != 2 && questsLogoJump.isStarted) questsLogoJump.end()
		achievementsSection.visibility = if (index == 3) View.VISIBLE else View.GONE
		profileSection.visibility = if (index == 4) View.VISIBLE else View.GONE
	}

	fun switchTab(index: Int) {
		applyTab(index)
		onTabChanged(index)
		if (index == 1) refreshTutorRoutes()
		if (index == 2) onQuestsSelected()
		if (index == 4) onProfileSelected()
	}

	scaffold.mountDuolingoShell(
		streakDays = -1,
		xpPoints = -1,
		activeTab = initialTab,
		hideTopBarTabs = setOf(2, 3, 4),
		onTabSelected = { index -> switchTab(index) }
	)

	scaffold.rebuildBody(preserveScroll = false) {
		val context = scaffold.currentContainer().context
		val dp = { n: Int -> scaffold.dp(n) }

		routesSection = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			visibility = View.VISIBLE
		}
		tutorSection = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			visibility = View.GONE
		}
		questsSection = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			visibility = View.GONE
		}
		achievementsSection = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			visibility = View.GONE
		}
		profileSection = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			visibility = View.GONE
		}

		// -----------------------------------------------------------------
		// TAB 0: CAMINO DE APRENDIZAJE (Roadmap activo directo + Cambiar roadmap)
		// -----------------------------------------------------------------
		scaffold.into(routesSection) {
			routesContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
			addView(routesContainer, LinearLayout.LayoutParams(-1, -2))
		}
		addView(routesSection, LinearLayout.LayoutParams(-1, -2))

		// -----------------------------------------------------------------
		// TAB 1: TUTOR IA (CHAT AUTÉNTICO CON RUPI - ESTILO SLATE / DUOLINGO)
		// -----------------------------------------------------------------
		scaffold.into(tutorSection) {
			buildTutorTab(
				scaffold, routesProvider, onAskTutor,
				onLoadConsent = { onResult ->
					tutorConsentActions?.load?.invoke(onResult) { /* el chat sigue disponible si la lectura falla, como en la web */ }
				},
				onLoadSupport = onLoadTutorSupport
			)
		}
		addView(tutorSection, LinearLayout.LayoutParams(-1, -2))

		// -----------------------------------------------------------------
		// TAB 2: MISIONES RUPI — metas, reto del día y avance con la misma lógica.
		// -----------------------------------------------------------------
		scaffold.into(questsSection) {
			fun missionPanel(art: Int, description: String, action: (() -> Unit)? = null) {
				val panel = ImageView(context).apply {
					setImageResource(art)
					adjustViewBounds = true
					scaleType = ImageView.ScaleType.FIT_CENTER
					contentDescription = description
					if (action != null) {
						isFocusable = true
						setOnClickListener { action() }
						val ripple = android.util.TypedValue()
						context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
						if (ripple.resourceId != 0) foreground = context.getDrawable(ripple.resourceId)
					}
				}
				addView(panel, LinearLayout.LayoutParams(-1, -2))
			}
			questsLogoJump = questsHeader(onOpenReviewLibrary)
			val liveHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
			addView(liveHost, LinearLayout.LayoutParams(-1, -2))
			onQuestsReady(liveHost)
			val eventCard = android.view.LayoutInflater.from(context)
                .inflate(R.layout.inca_event_banner, questsSection, false)
            eventCard.findViewById<TextView>(R.id.inca_event_title).typeface = RupiUi.fontTitle(context)
            eventCard.findViewById<TextView>(R.id.inca_event_description).typeface = RupiUi.fontBold(context)
            eventCard.setOnClickListener {
                context.startActivity(android.content.Intent(context, IncaEventActivity::class.java))
            }
            IncaEventCard.bind(context, eventCard)
            onEventCardReady(eventCard)
            addView(eventCard)
			missionPanel(R.drawable.mission_challenge, "Comenzar reto diario escolar para duplicar tus puntos", onOpenDailyChallenge)
		}
		addView(questsSection, LinearLayout.LayoutParams(-1, -2))

		// -----------------------------------------------------------------
		// TAB 3: LOGROS Y AULA (Trofeos y Tablero Escolar)
		// -----------------------------------------------------------------
		scaffold.into(achievementsSection) {
			fun compactAction(label: String, iconRes: Int, kind: RupiUi.Kind, action: () -> Unit) {
				val actionButton = Button(context).apply {
					text = label
					isAllCaps = false
					minHeight = dp(48)
					minWidth = dp(48)
					stateListAnimator = null
					typeface = RupiUi.fontExtraBold(context)
					textSize = 14f
					setTextColor(RupiUi.tactileText(kind))
					background = RupiUi.tactile(context, kind, radiusDp = 14)
					val icon = context.getDrawable(iconRes)?.mutate()?.apply { setTint(kind.text) }
					setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
					compoundDrawablePadding = dp(7)
					setPadding(dp(14), dp(8), dp(14), dp(12))
					setOnClickListener { action() }
				}
				scaffold.currentContainer().addView(actionButton, LinearLayout.LayoutParams(-2, dp(52)).apply {
					gravity = Gravity.CENTER_HORIZONTAL
					topMargin = dp(8)
					bottomMargin = dp(4)
				})
			}

			heroCard {
				chip("TABLERO Y TROFEOS", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST, iconRes = R.drawable.ic_award)
				text("Tus logros escolares", 24)
				muted("Descubre tus medallas y celebra lo que aprendes.")
				addView(ImageView(context).apply {
					setImageResource(R.drawable.achievements_medals)
					adjustViewBounds = true
					scaleType = ImageView.ScaleType.FIT_CENTER
					contentDescription = "Rupi presenta tres medallas: copa, estrella y libro."
				}, LinearLayout.LayoutParams(-1, -2))
				compactAction("Ver mis trofeos", R.drawable.ic_award, RupiUi.Kind.LOGIN_ORANGE) { onOpenAchievements() }
			}

			card {
				text("Unirme a mi aula", 23)
				muted("Escribe el código que te dio tu profe para aprender con tu clase.")
				val code = input("Código de aula", hintText = "Ej. AYACUCHO2026")
				code.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
				code.filters = arrayOf(InputFilter.LengthFilter(40), InputFilter.AllCaps())
				compactAction("Unirme al aula", R.drawable.ic_check, RupiUi.Kind.LEAF) {
					val rawCode = code.text.toString().trim()
					if (rawCode.isNotBlank()) onJoinByCode(rawCode)
					else scaffold.showLocalNotice("Escribe el código de tu aula para unirte.")
				}
				chip("ⓘ  Pídele el código a tu profesor o profesora.", RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST)
			}
		}
		addView(achievementsSection, LinearLayout.LayoutParams(-1, -2))

		// -----------------------------------------------------------------
		// TAB 4: PERFIL DEL ESTUDIANTE (datos reales del panel; ver ProfileScreen.kt)
		// -----------------------------------------------------------------
		scaffold.into(profileSection) {
			val summaryHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
			addView(summaryHost, LinearLayout.LayoutParams(-1, -2))
			onProfileReady(summaryHost)
			val badgesHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
			addView(badgesHost, LinearLayout.LayoutParams(-1, -2))
			onBadgesReady(badgesHost)
			val noticesHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
			addView(noticesHost, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
			onNoticesReady(noticesHost)
			// Permiso del apoderado para la Tutoría IA, igual que la tarjeta de Mi Perfil en la web.
			if (tutorConsentActions != null) {
				val consentHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
				addView(consentHost, LinearLayout.LayoutParams(-1, -2))
				renderTutorConsentCard(scaffold, consentHost, tutorConsentActions)
			}

			renderProfileActions(scaffold, onOpenNotifications, onOpenSavedSummaries, onOpenCompleted, onLogout)
		}
		addView(profileSection, LinearLayout.LayoutParams(-1, -2))
		// Al volver de una pantalla secundaria se conserva la pestaña donde estaba el estudiante.
		applyTab(initialTab)
	}
	return routesContainer
}

private data class CaminoPage(val subject: String, val index: Int)

fun renderCaminoRoadmap(
	scaffold: ScreenScaffold,
	routesContainer: LinearLayout,
	topicsState: TopicsUiState,
	routeDetailState: RouteDetailUiState,
	activeRoute: LearningRouteSummary?,
	onOpenRoadmaps: (community: Boolean) -> Unit,
	onStartOfficial: (LearningRouteSummary) -> Unit,
	onRetryCatalog: () -> Unit,
	onOpenNode: (LearningRouteSummary, RouteNode) -> Unit,
	onBlockedNode: () -> Unit,
	extras: RouteExtras? = null,
	onOpenCalendar: ((LearningRouteSummary) -> Unit)? = null,
	onOpenDownloads: ((LearningRouteSummary) -> Unit)? = null
) {
	routesContainer.removeAllViews()
	if (!topicsState.routesLoaded) return
	val context = routesContainer.context

	scaffold.into(routesContainer) {
		if (activeRoute == null && StudentIdentity.schoolName == "" && topicsState.routes.none { it.isCommunity }) {
            andeanWelcomeBanner(
                "CAMINO RUPI", "¡Hola${StudentIdentity.greetingSuffix()}!",
                "Elige una aventura y aprende a tu ritmo.", compact = true
            )
            val suggested = topicsState.catalog.orEmpty().firstOrNull()
            if (suggested != null) {
                stickerCard {
                    val cover = ImageView(context).apply {
                        setImageResource(routeIllustration(suggested.title, suggested.areaName))
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        background = RupiUi.rounded(RupiUi.PAPER, dp(14).toFloat())
                        clipToOutline = true
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    val height = (context.resources.configuration.screenWidthDp * 0.37f).toInt().coerceIn(108, 175)
                    addView(cover, LinearLayout.LayoutParams(-1, dp(height)).apply { bottomMargin = dp(8) })
                    chip(suggested.areaName.ifBlank { "Ruta oficial" }, RupiUi.LEAF_SOFT, RupiUi.SOFT_LINE, RupiUi.FOREST)
                    text(suggested.title.removePrefix(suggested.areaName + ": ").ifBlank { suggested.title }, 22)
                    muted(listOf(suggested.gradeName, "${suggested.totalNodes} paradas").filter { it.isNotBlank() }.joinToString(" · "))
                    button("Empezar mi primera ruta", kind = RupiUi.Kind.TANGERINE, iconRes = R.drawable.ic_play) {
                        onStartOfficial(suggested)
                    }
                }
            } else {
                card {
                    when {
                        topicsState.catalogError != null -> {
                            muted(topicsState.catalogError)
                            button("Reintentar", kind = RupiUi.Kind.QUIET) { onRetryCatalog() }
                        }
                        topicsState.catalog == null -> muted("Buscando tu primera aventura…")
                        else -> muted("Aún no hay rutas oficiales publicadas.")
                    }
                }
            }
            button("Explorar todas las rutas", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_compass) {
                onOpenRoadmaps(false)
            }
            return@into
        }
		if (activeRoute == null) {
			card {
				text("¡Aprende jugando${StudentIdentity.greetingSuffix()}!", 19)
				muted("Elige una ruta oficial de Rupi y empieza tu primera parada.")
			}
            topicsState.catalog.orEmpty().firstOrNull()?.let { route ->
                card {
                    routeCover(route.title, route.areaName)
                    text(route.title, 20)
                    muted(route.subtitleText())
                    button("Empezar roadmap", kind = RupiUi.Kind.LEAF, iconRes = R.drawable.ic_play) { onStartOfficial(route) }
                }
            }
            button("Explorar Roadmaps RUPI", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_compass) { onOpenRoadmaps(false) }
			return@into
		}

		val loadedForActive = routeDetailState.detail != null &&
			(routeDetailState.route?.versionRouteId == activeRoute.versionRouteId ||
				routeDetailState.detail.route.versionRouteId == activeRoute.versionRouteId)

		if (loadedForActive) {
			renderRouteDetailContent(
				context = context,
				state = routeDetailState,
				onOpenNode = onOpenNode,
				onBlockedNode = onBlockedNode,
				onChangeRoadmap = { onOpenRoadmaps(activeRoute.isCommunity) },
				extras = extras,
				onOpenCalendar = onOpenCalendar,
				onOpenDownloads = onOpenDownloads
			)
		} else {
			button("Cambiar roadmap", kind = RupiUi.Kind.QUIET, iconRes = R.drawable.ic_compass) {
				onOpenRoadmaps(activeRoute.isCommunity)
			}
			card {
				text(activeRoute.title, 18)
				muted("Abriendo tu roadmap…")
			}
		}
	}
}

fun renderTopicsRoutesList(
	scaffold: ScreenScaffold,
	routesContainer: LinearLayout,
	state: TopicsUiState,
	onOpenRoute: (LearningRouteSummary) -> Unit
) {
	lastTopicsStateCache = state
	lastOnOpenRouteCache = onOpenRoute

	routesContainer.removeAllViews()
	if (!state.routesLoaded) return
	val context = routesContainer.context
	val dp = { n: Int -> scaffold.dp(n) }

	scaffold.into(routesContainer) {
		val displayedRoutes = if (selectedRouteFilter == 0) {
			state.routes.filter { !it.isCommunity }
		} else {
			state.routes.filter { it.isCommunity }
		}

		if (displayedRoutes.isEmpty()) {
			if (selectedRouteFilter == 1) {
				card {
					text("Comunidad y Profesores", 16)
					muted("Rutas de tus docentes a las que te has unido con código. Cuando tu docente comparta una ruta, aparecerá aquí.")
				}
			} else {
				card { muted("Todavia no estas en ninguna ruta. Pidele a tu profe el codigo de clase para unirte.") }
			}
			return@into
		}

		// Agrupar con jerarquia visual: rutas del grado real del estudiante vs otras rutas.
		// Mientras no se conoce su grado, todas se muestran juntas.
		val myGradeNumber = StudentIdentity.gradeNumber(StudentIdentity.gradeName)
		val isMyGrade = { route: LearningRouteSummary ->
			myGradeNumber == null || StudentIdentity.gradeNumber(route.gradeName) == myGradeNumber
		}
		val myGradeRoutes = displayedRoutes.filter(isMyGrade)
		val otherRoutes = displayedRoutes.filterNot(isMyGrade)

		fun renderRouteCard(route: LearningRouteSummary, isPriority: Boolean) {
			val cardLayout = LinearLayout(context).apply {
				orientation = LinearLayout.VERTICAL
				background = if (isPriority) RupiUi.ayacuchoCard(context) else RupiUi.card(context)
				setPadding(dp(16), dp(16), dp(16), dp(16))
				isClickable = true
				isFocusable = true
				contentDescription = "${route.title}. ${route.areaName}. ${route.completedNodes} de ${route.totalNodes} paradas."
				setOnClickListener { onOpenRoute(route) }
			}

            val art = routeIllustration(route.title, route.areaName)
            cardLayout.addView(ImageView(context).apply {
                setImageResource(art)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = RupiUi.rounded(RupiUi.PAPER, dp(12).toFloat())
                clipToOutline = true
            }, LinearLayout.LayoutParams(-1, dp(118)).apply { bottomMargin = dp(6) })
			// Fila superior: Chip de Area tematica + Chip de Grado
			val chipsRow = LinearLayout(context).apply {
				orientation = LinearLayout.HORIZONTAL
				gravity = Gravity.CENTER_VERTICAL
			}
			val (areaColor, areaBorder, areaText) = when {
				route.areaName.contains("Matem", ignoreCase = true) ->
					Triple(Color.rgb(238, 246, 251), Color.rgb(147, 196, 223), RupiUi.SKY_DARK)
				route.areaName.contains("Comun", ignoreCase = true) ->
					Triple(Color.rgb(255, 243, 240), Color.rgb(254, 189, 173), RupiUi.ORANGE_DARK)
				route.areaName.contains("Cien", ignoreCase = true) ->
					Triple(RupiUi.LEAF_SOFT, Color.rgb(182, 211, 168), RupiUi.LEAF_DARK)
				else ->
					Triple(Color.rgb(255, 250, 235), Color.rgb(255, 224, 138), RupiUi.SUN_DARK)
			}
			chipsRow.addView(TextView(context).apply {
				text = route.areaName.ifBlank { "Ruta Escolar" }
				typeface = RupiUi.fontExtraBold(context)
				textSize = 11.5f
				setTextColor(areaText)
				background = RupiUi.rounded(areaColor, dp(12).toFloat(), dp(1), areaBorder)
				setPadding(dp(10), dp(4), dp(10), dp(4))
			})
			if (route.gradeName.isNotBlank()) {
				chipsRow.addView(TextView(context).apply {
					text = route.gradeName
					typeface = RupiUi.fontBold(context)
					textSize = 11.5f
					setTextColor(RupiUi.MUTED)
					background = RupiUi.rounded(Color.WHITE, dp(12).toFloat(), dp(1), RupiUi.LINE)
					setPadding(dp(8), dp(4), dp(8), dp(4))
				}, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
			}
			cardLayout.addView(chipsRow, LinearLayout.LayoutParams(-1, -2))

			// Titulo grande y legible de la ruta
			cardLayout.addView(TextView(context).apply {
				text = route.title
				typeface = RupiUi.fontTitle(context)
				textSize = 18f
				setTextColor(RupiUi.FOREST)
				setPadding(0, dp(8), 0, dp(4))
				setLineSpacing(0f, 1.15f)
			})

			// Barra de progreso 3D
			val progressRow = LinearLayout(context).apply {
				orientation = LinearLayout.HORIZONTAL
				gravity = Gravity.CENTER_VERTICAL
				setPadding(0, dp(4), 0, dp(4))
			}
			val pct = if (route.totalNodes > 0) ((route.completedNodes.toFloat() / route.totalNodes) * 100).toInt() else 0
			val bar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
				max = route.totalNodes.coerceAtLeast(1)
				progress = route.completedNodes
    progressTintList = ColorStateList.valueOf(if (route.isCompleted) RupiUi.LEAF else RupiUi.SUN_DARK)
				progressBackgroundTintList = ColorStateList.valueOf(RupiUi.PAPER_DEEP)
			}
			progressRow.addView(bar, LinearLayout.LayoutParams(0, dp(12), 1f))
			progressRow.addView(TextView(context).apply {
				text = "$pct%"
				typeface = RupiUi.fontExtraBold(context)
				textSize = 12f
    setTextColor(if (route.isCompleted) RupiUi.LEAF_DARK else RupiUi.SUN_DARK)
			}, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
			cardLayout.addView(progressRow, LinearLayout.LayoutParams(-1, -2))

			// Detalle de paradas
			cardLayout.addView(TextView(context).apply {
				text = "${route.completedNodes} de ${route.totalNodes} paradas completadas"
				typeface = RupiUi.fontBody(context)
				textSize = 12.5f
				setTextColor(RupiUi.MUTED)
			})

			// Boton de accion tactil 3D
			val actionBtn = Button(context).apply {
				text = if (route.isCompleted) "REPASAR RUTA" else "CONTINUAR RUTA"
				isAllCaps = false
				typeface = RupiUi.fontExtraBold(context)
				textSize = 13.5f
				minimumHeight = dp(46)
    background = RupiUi.tactile(context, if (route.isCompleted) RupiUi.Kind.LEAF else RupiUi.Kind.SUN, radiusDp = 12)
    setTextColor(if (route.isCompleted) Color.WHITE else RupiUi.FOREST)
				setOnClickListener { onOpenRoute(route) }
			}
			cardLayout.addView(actionBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

			addView(cardLayout, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
		}

        val ordered = myGradeRoutes + otherRoutes
        val groups = ordered.groupBy { it.areaName.ifBlank { "Otras rutas" } }
        val selection = routesContainer.tag as? CaminoPage
        fun navigate(page: CaminoPage?) {
            routesContainer.tag = page
            renderTopicsRoutesList(scaffold, routesContainer, state, onOpenRoute)
            var ancestor = routesContainer.parent
            while (ancestor is View && ancestor !is android.widget.ScrollView) ancestor = ancestor.parent
            (ancestor as? android.widget.ScrollView)?.scrollTo(0, 0)
        }
        val matches = groups[selection?.subject]
        if (selection == null || matches == null) {
            routesContainer.tag = null
            val featured = ordered.firstOrNull { it.completedNodes > 0 && !it.isCompleted } ?: ordered.first()
            renderRouteCard(featured, true)
            section("Explora por materia")
            val config = context.resources.configuration
            val columns = if (config.screenWidthDp >= 360 && config.fontScale <= 1.15f) 2 else 1
            groups.keys.chunked(columns).forEach { subjects ->
                val row = LinearLayout(context)
                subjects.forEach { subject ->
                    val art = when {
                        subject.contains("comunic", true) -> R.drawable.materia_libro
                        subject.contains("matem", true) -> R.drawable.materia_abaco
                        subject.contains("arte", true) -> R.drawable.materia_paleta
                        subject.contains("ciencia", true) -> R.drawable.materia_microscopio
                        subject.contains("relig", true) -> R.drawable.materia_vela
                        else -> R.drawable.materia_brujula
                    }
                    val tile = LinearLayout(context).apply {
                        orientation = if (columns == 2 && subjects.size == 2) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        minimumHeight = dp(64)
                        setPadding(dp(8), dp(6), dp(8), dp(6))
                        background = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                            RupiUi.rounded(0xffffc487.toInt(), dp(16).toFloat(), dp(2), 0xffdf8d38.toInt()), null)
                        contentDescription = subject
                        isFocusable = true
                        setOnClickListener { navigate(CaminoPage(subject, 0)) }
                    }
                    tile.addView(ImageView(context).apply {
                        setImageResource(art)
                        background = RupiUi.rounded(0xffffe3bb.toInt(), dp(12).toFloat())
                        clipToOutline = true
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, dp(48), dp(48))
                    tile.addView(TextView(context).apply {
                        text = subject; textSize = 16f; gravity = Gravity.CENTER
                        setPadding(dp(5), dp(2), dp(5), dp(2))
                        typeface = RupiUi.fontExtraBold(context); setTextColor(RupiUi.FOREST)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    })
                    row.addView(tile, LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(dp(3),0,dp(3),0) })
                }
                addView(row, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(7) })
            }
        } else {
            button("‹   Camino", kind = RupiUi.Kind.QUIET) { navigate(null) }
            section(selection.subject)
            val last = (matches.size - 1) / 2
            val page = selection.index.coerceIn(0, last)
            matches.drop(page * 2).take(2).forEach { renderRouteCard(it, isMyGrade(it)) }
            if (last > 0) {
                val pager = LinearLayout(context).apply { gravity = Gravity.CENTER }
                fun arrow(label: String, target: Int) {
                    pager.addView(android.widget.Button(context).apply {
                        text = label
                        contentDescription = if (target < page) "Página anterior" else "Página siguiente"
                        isEnabled = target in 0..last
                        setOnClickListener { navigate(selection.copy(index = target)) }
                    })
                }
                arrow("‹", page - 1)
                pager.addView(TextView(context).apply { text = "${page + 1} de ${last + 1}"; setTextColor(RupiUi.FOREST) })
                arrow("›", page + 1)
                addView(pager)
            }
        }
	}
}
