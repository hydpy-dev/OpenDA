/**
 * Copyright (c) 2021 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.utils;

import java.util.Properties;

import org.apache.commons.lang3.StringUtils;

/**
 * Utils for accessing {@link java.util.Properties}.
 *
 * @author Gernot Belger
 */
public final class PropertiesUtils
{
  private PropertiesUtils( )
  {
    throw new UnsupportedOperationException();
  }

  public static String getOptionalSystemProperty( final String key, final String defaultValue )
  {
    final String value = System.getenv( key );
    if( StringUtils.isBlank( value ) )
      return defaultValue;

    return value;
  }

  public static String getRequiredProperty( final Properties properties, final String key )
  {
    final String value = properties.getProperty( key );
    if( StringUtils.isBlank( value ) )
      throw new RuntimeException( String.format( "Missing argument: %s", key ) );

    return value;
  }

  public static int getRequiredPropertyAsInt( final Properties properties, final String key )
  {
    final String value = getRequiredProperty( properties, key );
    return parseInt( key, value );
  }

  public static int getOptionalPropertyAsInt( final Properties properties, final String key, final int defaultValue )
  {
    final String value = properties.getProperty( key );
    if( StringUtils.isBlank( value ) )
      return defaultValue;

    return parseInt( key, value );
  }

  public static boolean getOptionalPropertyAsBoolean( final Properties properties, final String key, final boolean defaultValue )
  {
    final String value = properties.getProperty( key );
    if( StringUtils.isBlank( value ) )
      return defaultValue;

    return Boolean.parseBoolean( value );
  }

  public static <E extends Enum<E>> E getOptionalPropertyAsEnum( final Properties properties, final String key, final E defaultValue )
  {
    final String value = properties.getProperty( key );
    if( StringUtils.isBlank( value ) )
      return defaultValue;

    @SuppressWarnings( "unchecked" ) final E result = (E)Enum.valueOf( defaultValue.getClass(), value );
    return result;
  }

  private static int parseInt( final String key, final String value )
  {
    try
    {
      return Integer.parseInt( value );
    }
    catch( final NumberFormatException e )
    {
      final String mesage = String.format( "Value '%s' of environment variable '%s' must be an integer.", value, key );
      throw new RuntimeException( mesage, e );
    }
  }
}