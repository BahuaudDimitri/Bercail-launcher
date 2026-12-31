package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import assertk.assertions.isNull
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Test

/** The companion's face, as dots on a matrix: what each look lights, how it moves, when an eye turns into a sign. */
class FaceDrawingTest {
    private val colors = FaceColors(accent = Color(0xFFF6C28B))

    private fun face(look: FaceLook, blinks: Boolean = false) = FaceMotion(look, colors, blinks = blinks)

    /** Plays [seconds] of the face, at 20 frames per second as on the phone. */
    private fun FaceMotion.play(seconds: Float) = apply { repeat((seconds * 20).roundToInt()) { advance(0.05f) } }

    private fun onGrid(value: Float) = abs(value / FACE_PITCH - (value / FACE_PITCH).roundToInt()) < 0.001f

    @Test
    fun `au travail, les deux yeux s'allument, autant de points à gauche qu'à droite`() {
        val lit = face(FaceLook.Busy).dots()

        val left = lit.count { it.x < 0 }
        assertThat(left).isGreaterThan(100)
        assertThat(lit.count { it.x > 0 }).isEqualTo(left)
    }

    @Test
    fun `chaque point tombe sur la matrice, signe montré compris`() {
        listOf(FaceLook.Busy, FaceLook.Waiting, FaceLook.Failed, FaceLook.Sleepy, FaceLook.Asleep).forEach { look ->
            face(look).play(3f).dots().forEach { dot ->
                assertThat(onGrid(dot.x), "$look ${dot.x}").isEqualTo(true)
                assertThat(onGrid(dot.y), "$look ${dot.y}").isEqualTo(true)
            }
        }
    }

    @Test
    fun `un clignement ferme l'œil vite et le rouvre lentement`() {
        assertThat(faceBlink(0.04f)).isGreaterThan(0.2f)
        assertThat(faceBlink(0.09f)).isEqualTo(1f)
        assertThat(faceBlink(0.2f)).isGreaterThan(0.05f)
        assertThat(faceBlink(0.4f)).isEqualTo(0f)
        val closing = (0..100).first { faceBlink(it / 1000f) == 1f }
        val opening = (110..500).first { faceBlink(it / 1000f) == 0f } - 110
        assertThat(opening).isGreaterThan(closing * 2)
    }

    @Test
    fun `les yeux clignent tout seuls, de temps en temps`() {
        val busy = face(FaceLook.Busy, blinks = true)
        val shut = (1..400).map {
            busy.advance(0.05f)
            busy.shut()
        }

        assertThat(shut.count { it > 0.9f }).isGreaterThan(0)
        assertThat(shut.count { it == 0f }).isGreaterThan(300)
    }

    @Test
    fun `le regard dépasse sa nouvelle pose avant de s'y poser, comme sur un ressort`() {
        val busy = face(FaceLook.Busy).play(2f)
        assertThat(busy.lid).isGreaterThan(0.2f)

        busy.show(FaceLook.Waiting)
        val lids = (1..40).map {
            busy.advance(0.05f)
            busy.lid
        }

        assertThat(lids.min()).isLessThan(-0.01f)
        assertThat(abs(lids.last())).isLessThan(0.01f)
    }

    @Test
    fun `quand le PC attend, l'œil gauche se pince, puis devient un point d'interrogation, puis revient`() {
        val waiting = face(FaceLook.Waiting)

        assertThat(waiting.play(0.5f).morph(0)).isEqualTo(0f)
        assertThat(waiting.play(2.5f).morph(0)).isEqualTo(1f)
        assertThat(waiting.sign(0)).isEqualTo(FaceSign.Ask)
        assertThat(waiting.morph(1)).isEqualTo(0f)
        assertThat(waiting.play(2.5f).morph(0)).isEqualTo(0f)
    }

    @Test
    fun `quand trois sessions attendent, l'œil droit donne leur nombre`() {
        val waiting = face(FaceLook.Waiting).apply { this.waiting = 3 }.play(3f)

        assertThat(waiting.morph(1)).isEqualTo(1f)
        assertThat(waiting.sign(1)).isEqualTo(FaceSign.Three)
    }

    @Test
    fun `les nombres vont de 2 à 6, une seule session n'en montre pas`() {
        assertThat(FaceSign.count(1)).isNull()
        assertThat(FaceSign.count(2)).isEqualTo(FaceSign.Two)
        assertThat(FaceSign.count(6)).isEqualTo(FaceSign.Six)
        assertThat(FaceSign.count(7)).isNull()
    }

    @Test
    fun `les points d'un œil s'envolent un à un vers le signe`() {
        val waiting = face(FaceLook.Waiting).play(1.5f)
        val flying = waiting.dots().filter { it.x < 0 }

        assertThat(waiting.morph(0)).isGreaterThan(0f)
        assertThat(waiting.morph(0)).isLessThan(1f)
        assertThat(flying.count { !onGrid(it.x) || !onGrid(it.y) }).isGreaterThan(50)
    }

    @Test
    fun `au travail, aucun signe ne vient`() {
        val busy = face(FaceLook.Busy).play(3f)

        assertThat(busy.morph(0)).isEqualTo(0f)
        assertThat(busy.morph(1)).isEqualTo(0f)
    }

    @Test
    fun `au travail, il lit, réfléchit puis tape, chacun à son tour`() {
        val busy = face(FaceLook.Busy)
        val seen = (1..100).map { busy.play(1f).work }.toSet()

        assertThat(seen).isEqualTo(FaceWork.entries.toSet())
    }

    @Test
    fun `en échec, les deux yeux deviennent des croix, puis les paupières tombent`() {
        val failed = face(FaceLook.Failed).play(3f)

        val places = failed.dots().map { (it.x / FACE_PITCH).roundToInt() to (it.y / FACE_PITCH).roundToInt() }.toSet()
        assertThat(places.size).isEqualTo(FaceSign.Cross.dots.size * 2)
        assertThat(failed.play(3f).lid).isGreaterThan(0.3f)
    }

    @Test
    fun `fini, il se tasse, puis saute, et ne cligne jamais`() {
        val done = face(FaceLook.Done, blinks = true)

        assertThat(done.play(0.2f).lift).isGreaterThan(0.01f)
        val lifts = (1..20).map {
            done.advance(0.05f)
            done.lift
        }
        assertThat(lifts.min()).isLessThan(-0.05f)
        assertThat(
            (1..200).maxOf {
                done.advance(0.05f)
                done.shut()
            }
        ).isEqualTo(0f)
    }

    @Test
    fun `fini, des confettis de plusieurs couleurs partent du visage`() {
        val done = face(FaceLook.Done).play(0.8f)

        assertThat(done.dots().map { it.color.copy(alpha = 1f) }.toSet().size).isGreaterThan(3)
    }

    @Test
    fun `somnolent, les yeux sont à moitié fermés`() {
        val sleepy = face(FaceLook.Sleepy).play(2f)
        val busy = face(FaceLook.Busy).play(2f)

        assertThat(sleepy.dots().size).isLessThan(busy.dots().size)
    }

    @Test
    fun `endormi, les yeux sont fermés, plus encore que somnolent, et respirent sans cligner`() {
        val asleep = face(FaceLook.Asleep).play(2f)
        val sleepy = face(FaceLook.Sleepy).play(2f)

        assertThat(asleep.dots().size).isLessThan(sleepy.dots().size)
        assertThat(asleep.dots().size).isGreaterThan(0)
        assertThat(asleep.shut()).isEqualTo(0f)
    }

    @Test
    fun `à l'arrivée, les points partent d'ailleurs dans la matrice et finissent à leur place`() {
        val placed = face(FaceLook.Asleep).play(1f).dots()

        val start = arriving(placed, 0f)
        val nearly = arriving(placed, 0.9f)

        assertThat(arriving(placed, 1f)).isEqualTo(placed)
        assertThat(start.size).isEqualTo(placed.size)
        assertThat(start.zip(placed).count { (a, b) -> a.x != b.x || a.y != b.y }).isGreaterThan(placed.size / 2)
        assertThat(start.all { it.color.alpha == 0f }).isEqualTo(true)
        // One by one: near the end, most have landed, some still fly.
        val landed = nearly.zip(placed).count { (a, b) -> a == b }
        assertThat(landed).isGreaterThan(placed.size / 2)
        assertThat(landed).isLessThan(placed.size)
    }

    @Test
    fun `un point part toujours du même endroit d'une image à l'autre`() {
        val placed = face(FaceLook.Busy).play(1f).dots()

        assertThat(arriving(placed, 0.3f)).isEqualTo(arriving(placed, 0.3f))
    }

    @Test
    fun `une seule session sans témoin, à partir de deux, un témoin chacune sous les yeux`() {
        fun witnesses(vararg looks: FaceLook) = face(FaceLook.Busy).apply { sessions = looks.toList() }
            .play(0.5f).dots().count { it.y > (PIPS_ROW - 4) * FACE_PITCH }

        assertThat(witnesses(FaceLook.Busy)).isEqualTo(0)
        assertThat(witnesses(FaceLook.Busy, FaceLook.Waiting)).isGreaterThan(0)
        assertThat(witnesses(FaceLook.Busy, FaceLook.Waiting, FaceLook.Failed))
            .isGreaterThan(witnesses(FaceLook.Busy, FaceLook.Waiting))
    }

    @Test
    fun `une onde part du visage quand un signe arrive`() {
        val waiting = face(FaceLook.Waiting)

        assertThat(waiting.play(0.5f).glows().size).isEqualTo(2)
        assertThat(waiting.play(1f).glows().size).isEqualTo(3)
    }

    @Test
    fun `le même visage, joué deux fois, donne les mêmes points`() {
        val once = face(FaceLook.Waiting, blinks = true).play(4f).dots()
        val twice = face(FaceLook.Waiting, blinks = true).play(4f).dots()

        assertThat(twice).isEqualTo(once)
    }

    @Test
    fun `en relief, le milieu de l'œil brille plus que ses bords`() {
        val front = Triple(0f, 0f, 1f)

        assertThat(faceShade(0f, 0f, front)).isGreaterThan(faceShade(0.95f, 0f, front))
        assertThat(faceShade(0f, 0f, front)).isGreaterThan(faceShade(0f, -0.95f, front))
    }

    @Test
    fun `en relief, le reflet penche du côté où la lumière vient`() {
        val fromRight = Triple(0.6f, 0f, 0.8f)

        assertThat(faceShade(0.5f, 0f, fromRight)).isGreaterThan(faceShade(-0.5f, 0f, fromRight))
    }

    @Test
    fun `en relief, peu de nuances, pour peu de tracés par image`() {
        val lit = face(FaceLook.Busy).play(2f).dots()

        assertThat(lit.map { it.color }.toSet().size).isLessThan(6)
        assertThat(lit.map { it.color.alpha }.toSet().size).isGreaterThan(2)
    }

    @Test
    fun `endormi, il fait dodo quelques secondes, puis s'enroule en sphère`() {
        val asleep = face(FaceLook.Asleep)

        assertThat(asleep.play(DODO_SECONDS - 1f).orb).isEqualTo(0f)
        assertThat(asleep.play(3f).orb).isEqualTo(1f)
    }

    @Test
    fun `la sphère tourne, aucun point ne reste au même endroit`() {
        val asleep = face(FaceLook.Asleep).play(DODO_SECONDS + 3f)
        val before = asleep.dots().map { it.x to it.y }
        val after = asleep.play(2f).dots().map { it.x to it.y }

        assertThat(before.zip(after).count { (a, b) -> a == b }).isLessThan(before.size / 20)
    }

    @Test
    fun `réveillée, la sphère éclate puis ses points deviennent les yeux`() {
        val face = face(FaceLook.Asleep).play(DODO_SECONDS + 3f)
        val ball = face.dots().maxOf { abs(it.x) }

        face.show(FaceLook.Busy)
        val burst = face.play(0.4f).dots().maxOf { abs(it.x) }
        assertThat(burst).isGreaterThan(ball)
        assertThat(face.play(2f).orb).isEqualTo(0f)
        assertThat(face.dots().all { onGrid(it.x) && onGrid(it.y) }).isEqualTo(true)
    }

    @Test
    fun `la sphère se promène sur l'écran, un peu moins lumineuse que le dodo`() {
        val face = face(FaceLook.Asleep)
        val dodo = face.play(2f).dots().maxOf { it.color.alpha }
        val first = face.play(DODO_SECONDS + 3f).dots()
        val later = face.play(15f).dots()

        assertThat(abs(later.map { it.x }.average() - first.map { it.x }.average())).isGreaterThan(0.05)
        assertThat(dodo).isGreaterThan(0.9f)
        assertThat(later.maxOf { it.color.alpha }).isLessThan(dodo)
    }

    @Test
    fun `une activité imposée maintient le visage sur cette attitude`() {
        val reading = face(FaceLook.Busy).apply { forcedWork = FaceWork.Read }

        reading.play(40f)

        assertThat(reading.work).isEqualTo(FaceWork.Read)
        reading.forcedWork = FaceWork.Think
        reading.play(0.2f)
        assertThat(reading.work).isEqualTo(FaceWork.Think)
    }

    @Test
    fun `avec des sous-agents au travail, des satellites gravitent sur la matrice`() {
        val solo = face(FaceLook.Busy).play(1f).dots().size
        val withSubs = face(FaceLook.Busy).apply { subagents = 2 }.play(1f).dots().size

        assertThat(withSubs).isEqualTo(solo + 2)
    }

    @Test
    fun `un témoin somnolent reste calme, distinct d'une session qui travaille`() {
        val busy = face(FaceLook.Waiting).apply { sessions = listOf(FaceLook.Waiting, FaceLook.Busy) }.play(0.5f)
        val sleepy = face(FaceLook.Waiting).apply { sessions = listOf(FaceLook.Waiting, FaceLook.Sleepy) }.play(0.5f)

        val busyPips = busy.dots().count { it.y > (PIPS_ROW - 4) * FACE_PITCH }
        val sleepyPips = sleepy.dots().count { it.y > (PIPS_ROW - 4) * FACE_PITCH }
        assertThat(sleepyPips).isLessThan(busyPips)
    }

    @Test
    fun `la session en tête est soulignée sous son témoin`() {
        val plain = face(FaceLook.Waiting).apply { sessions = listOf(FaceLook.Busy, FaceLook.Waiting) }.play(0.5f)
        val marked = face(FaceLook.Waiting).apply {
            sessions = listOf(FaceLook.Busy, FaceLook.Waiting)
            lead = 1
        }.play(0.5f)

        val added = marked.dots().count { it.y > (PIPS_ROW + 2) * FACE_PITCH } -
            plain.dots().count { it.y > (PIPS_ROW + 2) * FACE_PITCH }
        assertThat(added).isEqualTo(3)
    }

    @Test
    fun `un changement d'état vers attente, fini ou échec lance aussitôt une onde`() {
        listOf(FaceLook.Waiting, FaceLook.Done, FaceLook.Failed).forEach { target ->
            val motion = face(FaceLook.Busy).play(0.5f)
            assertThat(motion.glows().size).isEqualTo(2)

            motion.show(target)
            assertThat(motion.glows().size).isEqualTo(3)
        }
    }

    @Test
    fun `de nuit, le visage s'atténue`() {
        val day = face(FaceLook.Busy).play(1f).dots().maxOf { it.color.alpha }
        val night = face(FaceLook.Busy).apply { nightDim = true }.play(1f).dots().maxOf { it.color.alpha }

        assertThat(night).isLessThan(day)
    }

    private fun expressiveFace(look: FaceLook, variant: FaceVariant? = null, seed: Int = 7) =
        FaceMotion(look, colors, seed = seed, blinks = true, expressive = true).apply {
            forcedVariant = variant
        }

    @Test
    fun `les 18 variantes Loona × Disney s'animent et éclairent la matrice`() {
        FaceLook.entries.forEach { look ->
            FaceVariant.entries.forEach { variant ->
                val dots = expressiveFace(look, variant).play(1.2f).dots()
                assertThat(dots.size, "$look $variant").isGreaterThan(0)
            }
        }
    }

    @Test
    fun `les micro-scènes déclenchent leurs effets spécifiques`() {
        val yawn = expressiveFace(FaceLook.Sleepy, FaceVariant.First)
        yawn.triggerScene(FaceScene.Yawn)
        assertThat(yawn.play(0.6f).glows().size).isEqualTo(3)

        val firefly = expressiveFace(FaceLook.Busy, FaceVariant.First)
        firefly.triggerScene(FaceScene.Firefly)
        assertThat(firefly.play(0.6f).glows().size).isEqualTo(3)

        val wink = expressiveFace(FaceLook.Busy, FaceVariant.First)
        wink.triggerScene(FaceScene.Wink)
        wink.play(0.25f)
        assertThat(wink.shutEye(1)).isGreaterThan(0.8f)
        assertThat(wink.shutEye(-1)).isLessThan(0.1f)

        val impatient = expressiveFace(FaceLook.Waiting, FaceVariant.First)
        impatient.triggerScene(FaceScene.Impatient)
        assertThat(impatient.play(1.2f).morph(0)).isEqualTo(0f)
    }

    @Test
    fun `au réveil de la sphère, la micro-scène d'étirement démarre automatiquement`() {
        val waking = expressiveFace(FaceLook.Asleep, FaceVariant.First).play(DODO_SECONDS + 3f)
        assertThat(waking.orb).isGreaterThan(0.5f)

        waking.show(FaceLook.Busy)
        assertThat(waking.activeScene).isEqualTo(FaceScene.WakeUp)
    }

    @Test
    fun `le ressenti de fin distingue Quick sans confettis, Sprint avec étoiles et Relief`() {
        val quick = expressiveFace(FaceLook.Busy).apply {
            doneFeel = FaceDoneFeel.Quick
            show(FaceLook.Done)
        }.play(0.6f)
        assertThat(quick.activeVariant).isEqualTo(FaceVariant.First)
        assertThat(quick.dots().none { it.color.copy(alpha = 1f) == colors.failed }).isEqualTo(true)

        val sprint = expressiveFace(FaceLook.Busy).apply {
            doneFeel = FaceDoneFeel.Sprint
            show(FaceLook.Done)
        }.play(0.6f)
        assertThat(sprint.activeVariant).isEqualTo(FaceVariant.Second)
        assertThat(sprint.dots().any { it.color.copy(alpha = 1f) == colors.gold }).isEqualTo(true)
        assertThat(sprint.dots().any { it.color.copy(alpha = 1f) == colors.blush }).isEqualTo(true)

        val relief = expressiveFace(FaceLook.Busy).apply {
            doneFeel = FaceDoneFeel.Relief
            show(FaceLook.Done)
        }.play(0.7f)
        assertThat(relief.activeVariant).isEqualTo(FaceVariant.Third)
        assertThat(relief.dots().any { it.color.copy(alpha = 1f) == colors.blush }).isEqualTo(true)
    }

    @Test
    fun `en attente prolongée, le visage passe de curieux à coucou puis boudeur`() {
        val waiting = expressiveFace(FaceLook.Waiting)
        assertThat(waiting.play(2f).activeVariant).isEqualTo(FaceVariant.First)
        assertThat(waiting.play(122f).activeVariant).isEqualTo(FaceVariant.Second)
        assertThat(waiting.play(20f).activeVariant).isEqualTo(FaceVariant.Third)
    }

    @Test
    fun `la variante aurore s'enroule vite en sphère et teinte vers la menthe`() {
        val aurora = expressiveFace(FaceLook.Asleep, FaceVariant.Third).play(AURORA_DODO_SECONDS + 2f)
        assertThat(aurora.orb).isEqualTo(1f)
        assertThat(aurora.dots().size).isGreaterThan(100)
    }

    @Test
    fun `en mode expressif, les variantes rêve, étourdi, eurêka et groove ajoutent leurs détails`() {
        val dream = expressiveFace(FaceLook.Asleep, FaceVariant.Second).play(1.5f)
        assertThat(dream.dots().any { it.color.copy(alpha = 1f) == colors.gold }).isEqualTo(true)

        val dizzy = expressiveFace(FaceLook.Failed, FaceVariant.Second).play(0.8f)
        assertThat(dizzy.dots().any { it.color.copy(alpha = 1f) == colors.gold }).isEqualTo(true)

        val eureka = expressiveFace(FaceLook.Busy, FaceVariant.Second).play(0.6f)
        assertThat(eureka.dots().any { it.color.copy(alpha = 1f) == colors.gold }).isEqualTo(true)

        val groove = expressiveFace(FaceLook.Busy, FaceVariant.Third).apply { forcedWork = FaceWork.Think }.play(1f)
        assertThat(groove.dots().size).isGreaterThan(100)
    }

    @Test
    fun `avec la même graine, le visage expressif reste déterministe`() {
        val first = expressiveFace(FaceLook.Busy, seed = 42).play(3f).dots()
        val second = expressiveFace(FaceLook.Busy, seed = 42).play(3f).dots()
        assertThat(second).isEqualTo(first)
    }
}
