package tv.cleanyour.core.planner

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.PackageName

/** The launcher's opt-in service for mapped remote buttons (TV/Input and app keys). */
object InputKeyHelper {
    val SERVICE = Component(PackageName("com.gathin.tvhome"), ".InputKeyService")
}
