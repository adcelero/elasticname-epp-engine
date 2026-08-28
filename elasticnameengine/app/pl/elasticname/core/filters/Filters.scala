package pl.elasticname.core.filters

import com.google.inject.Inject
import play.api.http.{DefaultHttpFilters, EnabledFilters}

/**
  * Created by explorer on 24.04.2018.
  */
class Filters @Inject() (
                        default: EnabledFilters,
                        accessLog: AccessLog
                        )
  extends DefaultHttpFilters(default.filters :+ accessLog: _*)
