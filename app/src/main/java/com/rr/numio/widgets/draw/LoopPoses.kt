package com.rr.numio.widgets.draw

import com.rr.numio.widgets.R

/**
 * The sixty poses of the little man, drawn in res/drawable/loop_man_00 to loop_man_59, and where they belong
 * on the clock. Its middle is (0, 0) and it is 300 wide.
 */
internal object LoopPoses {
    /** How far below the clock the middle of the big wheel is (res/drawable/loop_men) */
    const val WHEEL = 2700f
    const val HEAD = 13.5f

    val pictures = intArrayOf(
        R.drawable.loop_man_00, R.drawable.loop_man_01, R.drawable.loop_man_02, R.drawable.loop_man_03,
        R.drawable.loop_man_04, R.drawable.loop_man_05, R.drawable.loop_man_06, R.drawable.loop_man_07,
        R.drawable.loop_man_08, R.drawable.loop_man_09, R.drawable.loop_man_10, R.drawable.loop_man_11,
        R.drawable.loop_man_12, R.drawable.loop_man_13, R.drawable.loop_man_14, R.drawable.loop_man_15,
        R.drawable.loop_man_16, R.drawable.loop_man_17, R.drawable.loop_man_18, R.drawable.loop_man_19,
        R.drawable.loop_man_20, R.drawable.loop_man_21, R.drawable.loop_man_22, R.drawable.loop_man_23,
        R.drawable.loop_man_24, R.drawable.loop_man_25, R.drawable.loop_man_26, R.drawable.loop_man_27,
        R.drawable.loop_man_28, R.drawable.loop_man_29, R.drawable.loop_man_30, R.drawable.loop_man_31,
        R.drawable.loop_man_32, R.drawable.loop_man_33, R.drawable.loop_man_34, R.drawable.loop_man_35,
        R.drawable.loop_man_36, R.drawable.loop_man_37, R.drawable.loop_man_38, R.drawable.loop_man_39,
        R.drawable.loop_man_40, R.drawable.loop_man_41, R.drawable.loop_man_42, R.drawable.loop_man_43,
        R.drawable.loop_man_44, R.drawable.loop_man_45, R.drawable.loop_man_46, R.drawable.loop_man_47,
        R.drawable.loop_man_48, R.drawable.loop_man_49, R.drawable.loop_man_50, R.drawable.loop_man_51,
        R.drawable.loop_man_52, R.drawable.loop_man_53, R.drawable.loop_man_54, R.drawable.loop_man_55,
        R.drawable.loop_man_56, R.drawable.loop_man_57, R.drawable.loop_man_58, R.drawable.loop_man_59
    )

    /** Left, top, width and height of each picture */
    val boxes = arrayOf(
        intArrayOf(-6, -105, 47, 111), intArrayOf(-6, -105, 70, 111), intArrayOf(-6, -103, 57, 109), intArrayOf(-6, -101, 63, 107),
        intArrayOf(-6, -97, 67, 103), intArrayOf(-6, -92, 62, 131), intArrayOf(-6, -87, 75, 131), intArrayOf(-6, -80, 90, 127),
        intArrayOf(-6, -73, 86, 126), intArrayOf(-6, -65, 93, 122), intArrayOf(-6, -56, 98, 119), intArrayOf(-6, -47, 103, 115),
        intArrayOf(-6, -37, 107, 113), intArrayOf(-6, -27, 109, 108), intArrayOf(-6, -17, 111, 106), intArrayOf(-6, -7, 111, 101),
        intArrayOf(-6, -6, 111, 107), intArrayOf(-6, -6, 109, 111), intArrayOf(-6, -6, 107, 117), intArrayOf(-6, -6, 103, 119),
        intArrayOf(-6, -6, 98, 123), intArrayOf(-6, -6, 93, 124), intArrayOf(-6, -6, 86, 126), intArrayOf(-6, -6, 79, 126),
        intArrayOf(-12, -6, 77, 126), intArrayOf(-23, -6, 79, 125), intArrayOf(-16, -6, 63, 127), intArrayOf(-15, -6, 52, 128),
        intArrayOf(-29, -6, 56, 129), intArrayOf(-38, -6, 55, 129), intArrayOf(-17, -6, 52, 130), intArrayOf(-17, -6, 54, 129),
        intArrayOf(-27, -6, 51, 129), intArrayOf(-37, -6, 52, 128), intArrayOf(-47, -6, 67, 127), intArrayOf(-56, -6, 78, 125),
        intArrayOf(-65, -6, 75, 124), intArrayOf(-73, -6, 79, 125), intArrayOf(-80, -6, 86, 93), intArrayOf(-87, -16, 93, 86),
        intArrayOf(-92, -65, 98, 121), intArrayOf(-97, -69, 103, 116), intArrayOf(-101, -74, 107, 111), intArrayOf(-103, -79, 109, 106),
        intArrayOf(-105, -84, 111, 101), intArrayOf(-105, -89, 111, 96), intArrayOf(-105, -95, 111, 101), intArrayOf(-103, -100, 109, 106),
        intArrayOf(-101, -106, 107, 112), intArrayOf(-97, -112, 103, 118), intArrayOf(-92, -118, 98, 124), intArrayOf(-87, -123, 93, 129),
        intArrayOf(-80, -73, 92, 79), intArrayOf(-73, -80, 87, 86), intArrayOf(-65, -87, 81, 93), intArrayOf(-56, -92, 75, 98),
        intArrayOf(-47, -97, 68, 103), intArrayOf(-37, -101, 61, 107), intArrayOf(-27, -103, 54, 109), intArrayOf(-17, -105, 64, 111)
    )

    /** The middle of his head */
    val heads = arrayOf(
        floatArrayOf(18.0f, -69.0f), floatArrayOf(25.1f, -66.7f), floatArrayOf(31.4f, -61.3f), floatArrayOf(36.9f, -55.3f),
        floatArrayOf(41.5f, -48.9f), floatArrayOf(33.6f, -32.0f), floatArrayOf(42.3f, -27.8f), floatArrayOf(50.6f, -24.2f),
        floatArrayOf(47.6f, -18.8f), floatArrayOf(46.4f, -14.2f), floatArrayOf(55.4f, -8.0f), floatArrayOf(63.9f, -2.6f),
        floatArrayOf(60.9f, 4.2f), floatArrayOf(57.2f, 10.1f), floatArrayOf(63.6f, 17.3f), floatArrayOf(69.4f, 23.4f),
        floatArrayOf(63.6f, 30.7f), floatArrayOf(57.2f, 36.7f), floatArrayOf(56.5f, 42.5f), floatArrayOf(54.8f, 46.3f),
        floatArrayOf(43.3f, 50.2f), floatArrayOf(32.3f, 52.3f), floatArrayOf(29.4f, 54.3f), floatArrayOf(25.9f, 54.8f),
        floatArrayOf(15.9f, 54.9f), floatArrayOf(6.8f, 53.9f), floatArrayOf(6.0f, 55.8f), floatArrayOf(5.2f, 57.0f),
        floatArrayOf(-1.3f, 58.2f), floatArrayOf(-7.9f, 58.6f), floatArrayOf(9.0f, 59.0f), floatArrayOf(7.9f, 58.6f),
        floatArrayOf(1.3f, 58.2f), floatArrayOf(-5.2f, 57.0f), floatArrayOf(-6.0f, 55.8f), floatArrayOf(-6.8f, 53.9f),
        floatArrayOf(-12.7f, 51.9f), floatArrayOf(-24.4f, 53.7f), floatArrayOf(-37.1f, 20.8f), floatArrayOf(-40.9f, 4.1f),
        floatArrayOf(-45.8f, -45.1f), floatArrayOf(-45.7f, -49.2f), floatArrayOf(-51.2f, -53.7f), floatArrayOf(-56.3f, -58.5f),
        floatArrayOf(-54.8f, -63.7f), floatArrayOf(-52.8f, -69.1f), floatArrayOf(-56.2f, -74.7f), floatArrayOf(-59.0f, -80.5f),
        floatArrayOf(-55.2f, -86.3f), floatArrayOf(-50.7f, -92.1f), floatArrayOf(-51.6f, -97.9f), floatArrayOf(-51.8f, -103.5f),
        floatArrayOf(-32.1f, -53.1f), floatArrayOf(-27.4f, -57.4f), floatArrayOf(-22.2f, -61.2f), floatArrayOf(-16.5f, -64.6f),
        floatArrayOf(-10.3f, -67.4f), floatArrayOf(-3.7f, -69.7f), floatArrayOf(3.3f, -71.2f), floatArrayOf(10.7f, -70.5f)
    )
}
