/**
 * Copyright (c) 2019 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.server;

import java.util.Collection;
import java.util.List;
import java.util.Properties;

import org.hydpy.openda.utils.PropertiesUtils;
import org.joda.time.Instant;
import org.openda.interfaces.IExchangeItem;
import org.openda.interfaces.IExchangeItem.Role;

/**
 * @author Gernot Belger
 */
abstract class AbstractServerItem<TYPE>
{
  private static final String TYPE_DOUBLE_0D = "Double0D";

  private static final String TYPE_DOUBLE_1D = "Double1D";

  private static final String TYPE_TIMESERIES_0D = "TimeSeries0D";

  private static final String TYPE_TIMESERIES_1D = "TimeSeries1D";

  private static final String TYPE_TIME = "TimeItem";

  private static final String TYPE_DURATION = "DurationItem";

  private static final String PROPERTY_METADATA_PREFIX = "hydpyioobject.";

  private static final String PROPERTY_METADATA_ROLE = PROPERTY_METADATA_PREFIX + "role";

  private static final String PROPERTY_METADATA_SHARED = PROPERTY_METADATA_PREFIX + "shared";

  private static final String PROPERTY_METADATA_SPLIT = PROPERTY_METADATA_PREFIX + "split";

  private final boolean m_isInitialStateShared;

  private final String m_id;

  public AbstractServerItem( final String id, final boolean isInitialStateShared )
  {
    m_id = id;
    m_isInitialStateShared = isInitialStateShared;
  }

  public final String getId( )
  {
    return m_id;
  }

  public final boolean isInitialStateShared( )
  {
    return m_isInitialStateShared;
  }

  public static AbstractServerItem< ? > fromHydPyType( final String id, final String hydPyType, final String[] itemNames, final Properties metadata )
  {
    final Role role = determineRole( metadata );
    final boolean isInitialStateShared = PropertiesUtils.getOptionalPropertyAsBoolean( metadata, PROPERTY_METADATA_SHARED, false );
    final boolean isSplit = PropertiesUtils.getOptionalPropertyAsBoolean( metadata, PROPERTY_METADATA_SPLIT, false );

    switch( hydPyType )
    {
      case TYPE_DOUBLE_0D:
        return new Double0DItem( id, role, isInitialStateShared );

      case TYPE_DOUBLE_1D:
        return new Double1DItem( id, role, isInitialStateShared );

      case TYPE_TIMESERIES_0D:
        return new Timeseries0DItem( id, role, isInitialStateShared );

      case TYPE_TIMESERIES_1D:
      {
        // FIXME: when using getitems and e.g. "sm.series", hydpy ignores the name element of its xml and generates its own names
        // Hence we have no influence on the id and can't to anything with it....

        if( isSplit )
          return new Timeseries1DMultiItem( id, role, isInitialStateShared, itemNames );

        return new Timeseries1DItem( id, role, isInitialStateShared );
      }

      case TYPE_TIME:
        return new TimeItem( id, role, isInitialStateShared );

      case TYPE_DURATION:
        return new DurationItem( id, role, isInitialStateShared );
    }

    throw new IllegalArgumentException( String.format( "Invalid item type: %s", hydPyType ) );
  }

  private static Role determineRole( final Properties metadata )
  {
    return PropertiesUtils.getOptionalPropertyAsEnum( metadata, PROPERTY_METADATA_ROLE, Role.InOut );
  }

  public static AbstractServerItem<Instant> newTimeItem( final String id, final Role role )
  {
    return new TimeItem( id, role, false );
  }

  public static AbstractServerItem<Long> newDurationItem( final String id, final Role role )
  {
    return new DurationItem( id, role, false );
  }

  public abstract Collection<HydPyExchangeItemDescription> getExchangeItemDescriptions( );

  public abstract TYPE parseValue( Instant startTime, Instant endTime, long stepSeconds, Object jsonValue ) throws HydPyServerException;

  public abstract List<IExchangeItem> toExchangeItems( final TYPE value );

  public abstract TYPE toValue( List<IExchangeItem> exItems );

  public abstract Object toJson( TYPE value );

  public abstract TYPE mergeToModelRange( TYPE initialRangeValue, TYPE currentRangeValue );

  public abstract TYPE restrictToCurrentRange( TYPE modelRangeValue, Instant currentStartTime, Instant currentEndTime );

  public abstract TYPE copy( TYPE value );
}