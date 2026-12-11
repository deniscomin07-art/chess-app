package com.komintsev.chess

/** Реальный ответ https://lichess.org/api/puzzle/daily (сохранён 08.12.2026) — для тестов. */
object TestData {
    const val DAILY_PUZZLE_JSON = """
{"game":{"id":"tDi2X7Na","perf":{"key":"classical","name":"Classical"},"rated":true,
"players":[{"name":"aglakbebe1","id":"aglakbebe1","color":"white","rating":1668},{"name":"kostik705","id":"kostik705","color":"black","rating":1624}],
"pgn":"e4 c5 Nf3 Nc6 Bc4 d6 Nc3 e5 Bd5 Nf6 Bxc6+ bxc6 d3 Be7 O-O O-O h3 Be6 Ng5 h6 Nxe6 fxe6 Be3 d5 exd5 exd5 Ne2 d4 Bd2 e4 dxe4 Nxe4 Ng3 Nxg3 fxg3 Rxf1+ Qxf1 Rb8 b3 Qb6 Qf2 Rf8 Qe2 Bf6 Rb1 c4 Qe6+ Kh8 Qxc4 d3+ Kh2 dxc2 Rc1 Qf2 Rxc2","clock":"15+15"},
"puzzle":{"id":"RraDC","rating":1967,"plays":102106,"solution":["f6d4","c2c1","f2d2"],
"themes":["endgame","short","advantage","quietMove"],"fen":"5r1k/p5p1/2p2b1p/8/2Q5/1P4PP/P1RB1qPK/8 b - - 0 1","lastMove":"c1c2","initialPly":54}}
"""
    const val PUZZLE_FEN_BOARD = "5r1k/p5p1/2p2b1p/8/2Q5/1P4PP/P1RB1qPK/8"
}
