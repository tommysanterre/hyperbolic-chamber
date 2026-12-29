package ca.tommysanterre.snackloop

enum class MovementVideo(private val youtubeId: String) {
    DEAD_HANG("Nc-JGSZZMAQ"),
    DEEP_SQUAT_HOLD("imEMXvKlf-E"),
    BAND_PULL_APARTS("jq5Ojxrcxyw"),
    BAND_SHOULDER_PASS_THROUGHS("xaSsrvN9Bv0"),
    THREE_POINT_BRIDGE("mHYnLwnKXkA"),
    SCAPULAR_PULL_UPS("R7sqe83XsRY"),
    LUNGE_HAMSTRING_ROCK_BACK("eZUi5HzaSSM"),
    HIP_SWITCHES("CVVg8haOYlQ"),
    BEAR_PLANK_HOLD("T5fl1TYukUY"),
    ARM_CIRCLES("WhAnHGhga98"),
    HIP_HINGE("e3bJ56AgCss"),
    BODYWEIGHT_SQUAT("P-yaD24bUE8"),
    HIP_FLEXOR_STRETCH("v8BltbKqSqI"),
    GOBLET_SQUAT("2NoGqVYAY70"),
    INCLINE_PUSH_UPS("Oy1AzohemMc"),
    PARALLEL_BAR_ROWS("AgR9le1wO9I"),
    HEEL_DIG_BRIDGES("5zFwQVgaCLk"),
    SUITCASE_CARRY("rFLjpF3YeoE"),
    DUMBBELL_RDL("EQ6n5JpFqzo"),
    TALL_KNEELING_DUMBBELL_PRESS("s5rK1y5Us2I"),
    BAND_ASSISTED_CHIN_UPS("3yHCbQsYYCM"),
    SUPPORTED_SPLIT_SQUAT("vUikQQsXCbg"),
    SUPPORTED_CALF_RAISES("Og5Sle5DEkc"),
    AB_WHEEL_ROLLOUTS("2Uw8oDIF2AY");

    val url: String get() = "https://www.youtube.com/watch?v=$youtubeId"
}
