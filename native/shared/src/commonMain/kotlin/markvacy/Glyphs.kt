package markvacy
// Vector geometry from Lucide v1.98.0 (ISC; see bundled license).
// One 24-unit grid, optically restrained strokes, round terminals and joins.
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

private data class IconPart(val data:String,val fill:Boolean=false)
private fun iconParts(kind:String):List<IconPart> = when(kind){
    "share"->listOf(IconPart("M12 2v13"),IconPart("m16 6-4-4-4 4"),IconPart("M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"))
    "merge"->listOf(IconPart("M10.0 8.0 H20.0 A2.0 2.0 0 0 1 22.0 10.0 V20.0 A2.0 2.0 0 0 1 20.0 22.0 H10.0 A2.0 2.0 0 0 1 8.0 20.0 V10.0 A2.0 2.0 0 0 1 10.0 8.0 Z"),IconPart("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"))
    "lock"->listOf(IconPart("M 11.0 16.0 A 1.0 1.0 0 1 0 13.0 16.0 A 1.0 1.0 0 1 0 11.0 16.0 Z"),IconPart("M5.0 10.0 H19.0 A2.0 2.0 0 0 1 21.0 12.0 V20.0 A2.0 2.0 0 0 1 19.0 22.0 H5.0 A2.0 2.0 0 0 1 3.0 20.0 V12.0 A2.0 2.0 0 0 1 5.0 10.0 Z"),IconPart("M7 10V7a5 5 0 0 1 10 0v3"))
    "tag"->listOf(IconPart("M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z"),IconPart("M 7.0 7.5 A 0.5 0.5 0 1 0 8.0 7.5 A 0.5 0.5 0 1 0 7.0 7.5 Z",true))
    "star"->listOf(IconPart("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z"))
    "calendar"->listOf(IconPart("M8 2v3"),IconPart("M16 2v3"),IconPart("M5.0 3.0 H19.0 A2.0 2.0 0 0 1 21.0 5.0 V19.0 A2.0 2.0 0 0 1 19.0 21.0 H5.0 A2.0 2.0 0 0 1 3.0 19.0 V5.0 A2.0 2.0 0 0 1 5.0 3.0 Z"),IconPart("M3 9h18"),IconPart("M8 13h.01"),IconPart("M12 13h.01"),IconPart("M16 13h.01"),IconPart("M8 17h.01"),IconPart("M12 17h.01"),IconPart("M16 17h.01"))
    "photo"->listOf(IconPart("m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16"),IconPart("M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2"),IconPart("M 12.0 7.0 A 1.0 1.0 0 1 0 14.0 7.0 A 1.0 1.0 0 1 0 12.0 7.0 Z",true),IconPart("M10.0 2.0 H20.0 A2.0 2.0 0 0 1 22.0 4.0 V14.0 A2.0 2.0 0 0 1 20.0 16.0 H10.0 A2.0 2.0 0 0 1 8.0 14.0 V4.0 A2.0 2.0 0 0 1 10.0 2.0 Z"))
    "up"->listOf(IconPart("m18 15-6-6-6 6"))
    "down"->listOf(IconPart("m6 9 6 6 6-6"))
    "sun"->listOf(IconPart("M 8.0 12.0 A 4.0 4.0 0 1 0 16.0 12.0 A 4.0 4.0 0 1 0 8.0 12.0 Z"),IconPart("M12 2v2"),IconPart("M12 20v2"),IconPart("m4.93 4.93 1.41 1.41"),IconPart("m17.66 17.66 1.41 1.41"),IconPart("M2 12h2"),IconPart("M20 12h2"),IconPart("m6.34 17.66-1.41 1.41"),IconPart("m19.07 4.93-1.41 1.41"))
    "moon"->listOf(IconPart("M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401"))
    "scan"->listOf(IconPart("M3 7V5a2 2 0 0 1 2-2h2"),IconPart("M17 3h2a2 2 0 0 1 2 2v2"),IconPart("M21 17v2a2 2 0 0 1-2 2h-2"),IconPart("M7 21H5a2 2 0 0 1-2-2v-2"),IconPart("M7 12h10"))
    "crop"->listOf(IconPart("M6 2v14a2 2 0 0 0 2 2h14"),IconPart("M18 22V8a2 2 0 0 0-2-2H2"))
    "expand"->listOf(IconPart("M8 3H5a2 2 0 0 0-2 2v3"),IconPart("M21 8V5a2 2 0 0 0-2-2h-3"),IconPart("M3 16v3a2 2 0 0 0 2 2h3"),IconPart("M16 21h3a2 2 0 0 0 2-2v-3"))
    "document"->listOf(IconPart("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z"),IconPart("M14 2v5a1 1 0 0 0 1 1h5"),IconPart("M10 9H8"),IconPart("M16 13H8"),IconPart("M16 17H8"))
    "text"->listOf(IconPart("M12 4v16"),IconPart("M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2"),IconPart("M9 20h6"))
    "sliders"->listOf(IconPart("M10 5H3"),IconPart("M12 19H3"),IconPart("M14 3v4"),IconPart("M16 17v4"),IconPart("M21 12h-9"),IconPart("M21 19h-5"),IconPart("M21 5h-7"),IconPart("M8 10v4"),IconPart("M8 12H3"))
    "export"->listOf(IconPart("M12 15V3"),IconPart("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"),IconPart("m7 10 5 5 5-5"))
    "plus"->listOf(IconPart("M5 12h14"),IconPart("M12 5v14"))
    "close"->listOf(IconPart("M18 6 6 18"),IconPart("m6 6 12 12"))
    "clear"->listOf(IconPart("M 2.0 12.0 A 10.0 10.0 0 1 0 22.0 12.0 A 10.0 10.0 0 1 0 2.0 12.0 Z"),IconPart("m15 9-6 6"),IconPart("m9 9 6 6"))
    "back"->listOf(IconPart("m15 18-6-6 6-6"))
    "next"->listOf(IconPart("m9 18 6-6-6-6"))
    "more"->listOf(IconPart("M 11.0 12.0 A 1.0 1.0 0 1 0 13.0 12.0 A 1.0 1.0 0 1 0 11.0 12.0 Z",true),IconPart("M 18.0 12.0 A 1.0 1.0 0 1 0 20.0 12.0 A 1.0 1.0 0 1 0 18.0 12.0 Z",true),IconPart("M 4.0 12.0 A 1.0 1.0 0 1 0 6.0 12.0 A 1.0 1.0 0 1 0 4.0 12.0 Z",true))
    "search"->listOf(IconPart("m21 21-4.34-4.34"),IconPart("M 3.0 11.0 A 8.0 8.0 0 1 0 19.0 11.0 A 8.0 8.0 0 1 0 3.0 11.0 Z"))
    "check"->listOf(IconPart("M20 6 9 17l-5-5"))
    "grid"->listOf(IconPart("M4.0 3.0 H9.0 A1.0 1.0 0 0 1 10.0 4.0 V9.0 A1.0 1.0 0 0 1 9.0 10.0 H4.0 A1.0 1.0 0 0 1 3.0 9.0 V4.0 A1.0 1.0 0 0 1 4.0 3.0 Z"),IconPart("M15.0 3.0 H20.0 A1.0 1.0 0 0 1 21.0 4.0 V9.0 A1.0 1.0 0 0 1 20.0 10.0 H15.0 A1.0 1.0 0 0 1 14.0 9.0 V4.0 A1.0 1.0 0 0 1 15.0 3.0 Z"),IconPart("M15.0 14.0 H20.0 A1.0 1.0 0 0 1 21.0 15.0 V20.0 A1.0 1.0 0 0 1 20.0 21.0 H15.0 A1.0 1.0 0 0 1 14.0 20.0 V15.0 A1.0 1.0 0 0 1 15.0 14.0 Z"),IconPart("M4.0 14.0 H9.0 A1.0 1.0 0 0 1 10.0 15.0 V20.0 A1.0 1.0 0 0 1 9.0 21.0 H4.0 A1.0 1.0 0 0 1 3.0 20.0 V15.0 A1.0 1.0 0 0 1 4.0 14.0 Z"))
    "theme"->listOf(IconPart("M 2.0 12.0 A 10.0 10.0 0 1 0 22.0 12.0 A 10.0 10.0 0 1 0 2.0 12.0 Z"),IconPart("M12 18a6 6 0 0 0 0-12z"))
    "edit"->listOf(IconPart("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z"),IconPart("m15 5 4 4"))
    "trash"->listOf(IconPart("M10 11v6"),IconPart("M14 11v6"),IconPart("M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6"),IconPart("M3 6h18"),IconPart("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"))
    "pulse"->listOf(IconPart("M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2"))
    "folder"->listOf(IconPart("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"))
    "restore"->listOf(IconPart("M2 13h8"),IconPart("M2 9V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-1"),IconPart("m7 16 3-3-3-3"))
    else->iconParts("folder")
}

@Composable internal fun Glyph(kind:String,color:Color,modifier:Modifier){
    val paths=remember(kind){iconParts(kind).map{PathParser().parsePathString(it.data).toPath() to it.fill}}
    Canvas(modifier){
        scale(size.width/24f,size.height/24f,pivot=Offset.Zero){
            paths.forEach{(path,fill)->
                if(fill)drawPath(path,color)
                else drawPath(path,color,style=Stroke(1.8f,cap=StrokeCap.Round,join=StrokeJoin.Round))
            }
        }
    }
}
