package com.rr.numio.widgets.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser

/**
 * Shadow characters, shown in the photo widgets until photos are chosen. Drawn for Numio.
 * Each is a dark outline with a line of light on the side the light comes from.
 */
internal object People {

    private const val SIDE = 600

    /** [light]: how far the dark part moves away from the light */
    private class Person(val light: Float, val phones: Boolean = false, vararg parts: String) {
        val outline: Path by lazy {
            Path().apply { parts.forEach { op(PathParser.createPathFromPathData(it), Path.Op.UNION) } }
        }
    }

    private class Scene(val person: Person, val wall: Int, val body: Int, val rim: Int, val zoom: Float = 1f)

    private val curls = Person(-9f, false,
            "M300 120C322 120 352 130 368 140C384 150 389 165 394 178C399 191 398 204 400 214C402 224 404 228 403 234C402 240 394 244 395 252C396 260 404 271 410 280C416 289 427 298 430 304C433 310 430 312 426 315C422 318 410 317 407 319C404 321 404 325 406 328C408 331 415 334 417 337C419 340 418 342 416 344C414 346 406 346 405 348C404 350 412 353 413 356C414 359 413 362 411 364C409 366 403 367 402 370C401 373 407 379 407 384C407 389 405 397 400 402C395 407 385 411 376 412C367 413 350 409 345 408C340 407 347 406 345 408C343 410 337 415 336 422C335 429 335 441 338 452C341 463 341 474 352 484C363 494 383 502 400 512C417 522 434 518 450 540C466 562 561 623 496 640C431 657 141 650 70 640C-1 630 69 598 76 580C83 562 94 545 110 532C126 519 155 512 170 504C185 496 193 493 200 482C207 471 210 457 212 440C214 423 217 404 214 380C211 356 198 331 196 300C194 269 193 227 200 200C207 173 223 154 240 140C257 126 278 120 300 120Z",
            "M330 330C339 320 361 324 372 322C383 320 390 318 396 318C402 318 409 320 410 322C411 324 402 328 400 332C398 336 394 341 396 346C398 351 407 356 412 362C417 368 423 376 424 384C425 392 424 403 420 412C416 421 407 432 398 436C389 440 377 441 366 438C355 435 344 428 336 418C328 408 319 395 318 380C317 365 321 340 330 330Z",
            "M312 132a40 40 0 1 0 80 0a40 40 0 1 0 -80 0Z",
            "M254 112a46 46 0 1 0 92 0a46 46 0 1 0 -92 0Z",
            "M200 124a46 46 0 1 0 92 0a46 46 0 1 0 -92 0Z",
            "M160 162a44 44 0 1 0 88 0a44 44 0 1 0 -88 0Z",
            "M142 212a42 42 0 1 0 84 0a42 42 0 1 0 -84 0Z",
            "M140 264a40 40 0 1 0 80 0a40 40 0 1 0 -80 0Z",
            "M150 314a38 38 0 1 0 76 0a38 38 0 1 0 -76 0Z",
            "M174 356a32 32 0 1 0 64 0a32 32 0 1 0 -64 0Z",
            "M358 160a26 26 0 1 0 52 0a26 26 0 1 0 -52 0Z",
            "M192 180a70 70 0 1 0 140 0a70 70 0 1 0 -140 0Z",
            "M170 260a60 60 0 1 0 120 0a60 60 0 1 0 -120 0Z",
            "M136 236a20 20 0 1 0 40 0a20 20 0 1 0 -40 0Z",
            "M304 96a26 26 0 1 0 52 0a26 26 0 1 0 -52 0Z",
            "M204 92a24 24 0 1 0 48 0a24 24 0 1 0 -48 0Z",
            "M382 136a14 14 0 1 0 28 0a14 14 0 1 0 -28 0Z",
            "M154 336a16 16 0 1 0 32 0a16 16 0 1 0 -32 0Z")

    private val bun = Person(9f, false,
            "M300 128C282 130 252 136 236 146C220 156 214 173 208 186C202 199 204 211 202 220C200 229 198 232 199 238C200 244 207 247 206 254C205 261 199 274 194 282C189 290 180 297 178 302C176 307 178 309 182 312C186 315 196 315 199 317C202 319 202 323 200 326C198 329 189 333 187 336C185 339 187 342 189 344C191 346 200 347 200 349C200 351 192 354 191 357C190 360 191 363 193 366C195 369 201 369 202 373C203 377 198 384 200 390C202 396 205 402 212 406C219 410 230 411 240 412C250 413 261 409 268 412C275 415 280 420 282 430C284 440 285 456 282 468C279 480 275 492 262 502C249 512 223 519 206 528C189 537 172 544 160 556C148 568 141 586 136 600C131 614 72 633 130 640C188 647 422 648 480 640C538 632 480 607 474 592C468 577 459 564 446 552C433 540 413 533 400 524C387 515 375 511 368 500C361 489 359 477 358 460C357 443 358 422 364 400C370 378 390 357 396 330C402 303 405 267 402 240C399 213 390 188 380 170C370 152 358 143 344 136C330 129 318 126 300 128Z",
            "M340 104a56 56 0 1 0 112 0a56 56 0 1 0 -112 0Z",
            "M214 180C209 168 234 144 250 132C266 120 290 111 310 110C330 109 352 116 368 128C384 140 396 159 404 180C412 201 415 226 414 250C413 274 407 301 400 320C393 339 380 358 372 360C364 362 357 347 350 330C343 313 342 282 330 260C318 238 300 214 280 200C260 186 219 192 214 180Z",
            "M392 330C397 328 408 349 410 360C412 371 403 382 404 392C405 402 415 418 414 420C413 422 402 412 396 404C390 396 381 385 380 372C379 359 387 332 392 330Z",
            "M358 60a14 14 0 1 0 28 0a14 14 0 1 0 -28 0Z")

    private val cap = Person(-9f, true,
            "M300 120C322 120 352 130 368 140C384 150 389 165 394 178C399 191 398 204 400 214C402 224 404 228 403 234C402 240 394 244 395 252C396 260 404 271 410 280C416 289 427 298 430 304C433 310 430 312 426 315C422 318 410 317 407 319C404 321 404 325 406 328C408 331 415 334 417 337C419 340 418 342 416 344C414 346 406 346 405 348C404 350 412 353 413 356C414 359 413 362 411 364C409 366 403 367 402 370C401 373 407 379 407 384C407 389 405 397 400 402C395 407 385 411 376 412C367 413 354 407 345 408C336 409 326 413 322 420C318 427 319 441 322 452C325 463 326 474 338 484C350 494 373 502 392 512C411 522 434 528 450 540C466 552 478 563 486 580C494 597 567 630 496 640C425 650 141 650 70 640C-1 630 69 598 76 580C83 562 94 545 110 532C126 519 152 512 170 504C188 496 204 493 214 482C224 471 226 457 226 440C226 423 219 404 214 380C209 356 198 331 196 300C194 269 193 227 200 200C207 173 223 154 240 140C257 126 278 120 300 120Z",
            "M196 214C195 202 196 165 204 150C212 135 234 112 250 104C266 96 299 94 316 96C333 98 361 110 372 120C383 130 394 155 398 166C402 177 394 191 402 196C410 201 445 200 456 204C467 208 482 218 484 222C486 226 481 231 470 232C459 233 428 227 404 226C380 225 327 221 300 222C273 223 229 237 214 236C199 235 197 226 196 214Z",
            "M226 400C212 397 183 408 170 420C157 432 148 453 150 470C152 487 154 508 180 520C206 532 268 540 300 540C332 540 361 532 370 520C379 508 364 478 352 470C340 462 317 475 300 470C283 465 263 452 250 440C237 428 240 403 226 400Z")

    /** From the front, with room for a clock above */
    private val front = Person(-9f, false,
            "M300 236C315 236 332 237 344 242C356 247 365 256 372 268C379 280 382 299 384 312C386 325 380 340 382 346C384 352 391 345 393 350C395 355 394 371 392 378C390 385 383 386 379 394C375 402 373 416 368 426C363 436 352 440 348 450C344 460 344 476 346 486C348 496 350 500 362 506C374 512 397 517 414 524C431 531 451 535 464 546C477 557 483 574 488 590C493 606 559 632 494 640C429 648 171 648 106 640C41 632 107 606 112 590C117 574 123 557 136 546C149 535 169 531 186 524C203 517 226 512 238 506C250 500 252 496 254 486C256 476 256 460 252 450C248 440 237 436 232 426C227 416 225 402 221 394C217 386 210 385 208 378C206 371 205 355 207 350C209 345 216 352 218 346C220 340 214 325 216 312C218 299 221 280 228 268C235 256 244 247 256 242C268 237 285 236 300 236Z",
            "M254 232a46 46 0 1 0 92 0a46 46 0 1 0 -92 0Z",
            "M214 240a42 42 0 1 0 84 0a42 42 0 1 0 -84 0Z",
            "M302 240a42 42 0 1 0 84 0a42 42 0 1 0 -84 0Z",
            "M184 268a38 38 0 1 0 76 0a38 38 0 1 0 -76 0Z",
            "M340 268a38 38 0 1 0 76 0a38 38 0 1 0 -76 0Z",
            "M174 306a32 32 0 1 0 64 0a32 32 0 1 0 -64 0Z",
            "M362 306a32 32 0 1 0 64 0a32 32 0 1 0 -64 0Z",
            "M180 342a24 24 0 1 0 48 0a24 24 0 1 0 -48 0Z",
            "M372 342a24 24 0 1 0 48 0a24 24 0 1 0 -48 0Z",
            "M240 270a60 60 0 1 0 120 0a60 60 0 1 0 -120 0Z",
            "M258 204a20 20 0 1 0 40 0a20 20 0 1 0 -40 0Z",
            "M312 206a18 18 0 1 0 36 0a18 18 0 1 0 -36 0Z",
            "M176 280a16 16 0 1 0 32 0a16 16 0 1 0 -32 0Z",
            "M391 284a17 17 0 1 0 34 0a17 17 0 1 0 -34 0Z")

    const val CURLS = 0
    const val BUN = 1
    const val CAP = 2
    const val FRONT = 3
    /** Close and light, so digits filled with it can be read on any card */
    const val NEAR = 4

    private val scenes = listOf(
        Scene(curls, 0xFFFF7A5C.toInt(), 0xFF241B4B.toInt(), 0xFFFFC21A.toInt()),
        Scene(bun, 0xFFF2B8C6.toInt(), 0xFF5A1230.toInt(), 0xFFFFF1DC.toInt()),
        Scene(cap, 0xFF7FC4B5.toInt(), 0xFF12324A.toInt(), 0xFFFFE08A.toInt()),
        Scene(front, 0xFFD9482F.toInt(), 0xFF241B4B.toInt(), 0xFFFFC21A.toInt()),
        Scene(cap, 0xFFFFD36B.toInt(), 0xFF1E8C7A.toInt(), 0xFFFFF6DF.toInt(), 1.25f)
    )

    private val made = arrayOfNulls<Bitmap>(scenes.size)
    private val alone = arrayOfNulls<Bitmap>(3)

    @Synchronized
    fun picture(i: Int): Bitmap = made[i] ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also {
        val s = scenes[i]
        val c = Canvas(it)
        c.drawColor(s.wall)
        c.scale(s.zoom, s.zoom, SIDE / 2f, SIDE / 2f)
        draw(c, s.person, s.body, s.rim)
        made[i] = it
    }

    /** What stands in front in [FRONT], at the same place, without the wall */
    @Synchronized
    fun front(): Bitmap = alone[0] ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also {
        draw(Canvas(it), front, scenes[FRONT].body, scenes[FRONT].rim)
        alone[0] = it
    }

    /** Someone cut out of the picture, seen well on a dark or a light card */
    @Synchronized
    fun cutOut(onDark: Boolean): Bitmap = alone[if (onDark) 1 else 2] ?: run {
        val b = RectF().also { curls.outline.computeBounds(it, true) }
        Bitmap.createBitmap(b.width().toInt(), (SIDE - b.top).toInt(), Bitmap.Config.ARGB_8888).also {
            val c = Canvas(it)
            c.translate(-b.left, -b.top)
            draw(c, curls, if (onDark) 0xFFD9482F.toInt() else 0xFF241B4B.toInt(), if (onDark) 0xFFFFE3B0.toInt() else 0xFFFF7A5C.toInt())
            alone[if (onDark) 1 else 2] = it
        }
    }

    private fun draw(c: Canvas, person: Person, body: Int, rim: Int) {
        val dark = Path(person.outline).apply {
            transform(Matrix().apply { setTranslate(person.light, 5f) })
            op(person.outline, Path.Op.INTERSECT)
        }
        c.drawPath(person.outline, fill(rim))
        c.drawPath(dark, fill(body))
        if (person.phones) {
            c.drawPath(PathParser.createPathFromPathData("M268 262C250 190 270 120 306 88"), fill(rim).apply {
                style = Paint.Style.STROKE; strokeWidth = 16f; strokeCap = Paint.Cap.ROUND
            })
            c.drawCircle(268f, 290f, 44f, fill(rim))
            c.drawCircle(264f, 290f, 28f, fill(body))
        }
    }
}
